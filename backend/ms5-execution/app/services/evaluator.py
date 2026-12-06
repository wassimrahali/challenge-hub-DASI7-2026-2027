"""Évaluation locale d'un code sur une liste de cas de test fournie."""
import asyncio
import time
from dataclasses import dataclass
from decimal import Decimal

from app.core.config import Settings
from app.executor.base import CodeExecutor, ExecutionLimits, TestCase, TestRunResult
from app.models.enums import StatutTest, Verdict
from app.schemas.external import CasDeTestDTO, Langage
from app.services.scoring import calculer_pourcentage, determiner_verdict


@dataclass(frozen=True)
class EvaluationSummary:
    results: list[tuple[CasDeTestDTO, TestRunResult]]
    verdict: Verdict
    pourcentage: Decimal
    duree_ms: int


class CodeEvaluationService:
    """Exécute le même moteur que le flux normal, sans DB ni appels inter-services."""

    def __init__(self, settings: Settings, executor: CodeExecutor) -> None:
        self.settings = settings
        self.executor = executor

    async def evaluate(
        self, *, code: str, langage: Langage, tests: list[CasDeTestDTO]
    ) -> EvaluationSummary:
        started = time.perf_counter()
        results = await asyncio.to_thread(self._run_all, code, langage, tests)
        duree_ms = int((time.perf_counter() - started) * 1000)
        return EvaluationSummary(
            results=results,
            verdict=determiner_verdict(run.statut for _, run in results),
            pourcentage=calculer_pourcentage(
                (test.poids, run.statut) for test, run in results
            ),
            duree_ms=duree_ms,
        )

    def _run_all(
        self, code: str, langage: Langage, tests: list[CasDeTestDTO]
    ) -> list[tuple[CasDeTestDTO, TestRunResult]]:
        results = []
        for test in tests:
            limits = ExecutionLimits(
                time_limit_ms=test.temps_limite_ms or self.settings.default_time_limit_ms,
                memory_limit_mb=test.memoire_limite_mb or self.settings.default_memory_limit_mb,
                max_output_chars=self.settings.max_output_chars,
            )
            result = self.executor.run_test(
                code=code,
                langage=langage,
                test_case=TestCase(
                    id=test.id,
                    input=test.input,
                    expected_output=test.output,
                ),
                limits=limits,
            )
            results.append((test, result))
        return results
