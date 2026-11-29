import os
import shutil
import subprocess
import tempfile
import time
import uuid
from pathlib import Path

from app.executor.base import CodeExecutor, ExecutionLimits, TestCase, TestRunResult
from app.schemas.external import Langage
from app.models.enums import StatutTest


class NotImplementedExecutor(CodeExecutor):
    """Stub conservé pour les tests et les intégrations qui le sélectionnent explicitement."""

    def run_test(self, *, code, langage, test_case, limits):
        raise NotImplementedError("L'exécuteur de code n'est pas encore implémenté")


class DockerCodeExecutor(CodeExecutor):
    """Exécute un cas dans un conteneur jetable, sans réseau et à ressources limitées."""

    def __init__(self, docker_binary: str = "docker", image: str = "challengehub-ms5-runner:local"):
        self.docker_binary = docker_binary
        self.image = image

    def run_test(
        self,
        *,
        code: str,
        langage: Langage,
        test_case: TestCase,
        limits: ExecutionLimits,
    ) -> TestRunResult:
        docker = shutil.which(self.docker_binary)
        if not docker:
            raise RuntimeError(f"Docker CLI introuvable: {self.docker_binary}")

        with tempfile.TemporaryDirectory(prefix="challengehub-ms5-") as temp_dir:
            work = Path(temp_dir)
            if langage is Langage.PYTHON:
                (work / "main.py").write_text(code, encoding="utf-8")
                command = "python3 /workspace/main.py"
                compilation = False
            elif langage is Langage.JAVA:
                (work / "Main.java").write_text(code, encoding="utf-8")
                command = "mkdir -p /tmp/classes && javac -encoding UTF-8 -d /tmp/classes /workspace/Main.java && java -Xms16m -Xmx{memory}m -cp /tmp/classes Main".format(memory=max(16, limits.memory_limit_mb - 64))
                compilation = True
            else:  # pragma: no cover - Pydantic validates the enum
                raise RuntimeError(f"Langage non supporté: {langage}")
            (work / "input.txt").write_text(test_case.input, encoding="utf-8")
            for path in work.iterdir():
                path.chmod(0o444)
            work.chmod(0o755)

            docker_args = [
                docker, "run", "--rm", "--name", f"ms5-run-{uuid.uuid4().hex}",
                "--network=none", "--read-only",
                "--cap-drop=ALL", "--security-opt=no-new-privileges",
                "--pids-limit=32", f"--memory={limits.memory_limit_mb}m",
                f"--memory-swap={limits.memory_limit_mb}m", "--cpus=1",
                "--user=65534:65534", "--tmpfs", "/tmp:rw,nosuid,size=64m",
                "--mount", f"type=bind,src={work},dst=/workspace,readonly",
                self.image, "sh", "-c", f"{command} < /workspace/input.txt",
            ]
            stdout_path, stderr_path = work / "stdout.log", work / "stderr.log"
            started = time.perf_counter()
            with stdout_path.open("wb") as stdout, stderr_path.open("wb") as stderr:
                process = subprocess.Popen(docker_args, stdout=stdout, stderr=stderr)
                deadline = started + max(0.05, limits.time_limit_ms / 1000)
                output_limit = max(256, limits.max_output_chars * 4)
                container_name = docker_args[docker_args.index("--name") + 1]
                timed_out = output_exceeded = False
                while process.poll() is None:
                    if time.perf_counter() >= deadline:
                        timed_out = True
                        subprocess.run([docker, "kill", container_name], capture_output=True, check=False, timeout=2)
                        if process.poll() is None:
                            process.kill()
                        break
                    if stdout_path.stat().st_size + stderr_path.stat().st_size > output_limit:
                        output_exceeded = True
                        subprocess.run([docker, "kill", container_name], capture_output=True, check=False, timeout=2)
                        if process.poll() is None:
                            process.kill()
                        break
                    time.sleep(0.01)
                process.wait()

            elapsed_ms = int((time.perf_counter() - started) * 1000)
            if timed_out:
                return TestRunResult(StatutTest.TIMEOUT, elapsed_ms, "Temps limite dépassé")
            if output_exceeded:
                return TestRunResult(StatutTest.RUNTIME_ERROR, elapsed_ms, "Sortie trop volumineuse")

            output = stdout_path.read_bytes()[:limits.max_output_chars * 4].decode("utf-8", errors="replace")
            error = stderr_path.read_bytes()[:limits.max_output_chars * 4].decode("utf-8", errors="replace")
            # Docker returns 137 when the kernel kills a process that exceeded memory.
            if process.returncode == 137:
                return TestRunResult(StatutTest.MEMORY_LIMIT, elapsed_ms, "Limite mémoire dépassée")
            if compilation and process.returncode != 0 and "error:" in error:
                return TestRunResult(StatutTest.COMPILATION_ERROR, elapsed_ms, error[:limits.max_output_chars])
            if process.returncode != 0:
                return TestRunResult(StatutTest.RUNTIME_ERROR, elapsed_ms, error[:limits.max_output_chars])

            actual = output.strip()
            expected = test_case.expected_output.strip()
            status = StatutTest.PASSED if actual == expected else StatutTest.WRONG_ANSWER
            return TestRunResult(status, elapsed_ms, output[:limits.max_output_chars])


def create_executor() -> CodeExecutor:
    return DockerCodeExecutor(
        docker_binary=os.getenv("DOCKER_BINARY", "docker"),
        image=os.getenv("EXECUTION_RUNNER_IMAGE", "challengehub-ms5-runner:local"),
    )
