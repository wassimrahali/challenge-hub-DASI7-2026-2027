"""Run one business service on the host with the existing Compose credentials.

No secrets are printed. --env-only creates an ignored, mode-600 file for IDE use.
Keep infrastructure/dependencies in Docker; stop the matching service container.
"""
import argparse
import json
import os
from pathlib import Path
import shlex
import subprocess

ROOT = Path(__file__).resolve().parents[2]
MODULES = {
    'ms1': ('user-service', 'backend/ms1-utilisateurs', 8081),
    'ms2': ('hackathon-service', 'backend/ms2-hackathon', 8082),
    'ms3': ('probleme-service', 'backend/ms3-problemes', 8083),
    'ms4': ('soumission-service', 'backend/ms4-soumissions', 8084),
    'ms5': ('execution-service', 'backend/ms5-execution', 8085),
    'ms6': ('classement-service', 'backend/ms6-classement', 8086),
    'ms7': ('talent-service', 'backend/ms7-talent', 8087),
}


def environment(service):
    config = json.loads(subprocess.check_output([
        'docker', 'compose', '-f', str(ROOT / 'infrastructure/docker-compose.yml'),
        '--profile', 'services', 'config', '--format', 'json'], cwd=ROOT))
    name, directory, port = MODULES[service]
    env = {k: str(v) for k, v in config['services'][name]['environment'].items() if v is not None}
    replacements = {'keycloak:8080': 'localhost:8180', 'execution-feign:8080': 'localhost:8088'}
    for hostname in ['postgres', 'mysql', 'mongo', 'rabbitmq', 'mailpit', 'config-server', 'eureka-server']:
        replacements[hostname + ':'] = 'localhost:'
    for key, value in list(env.items()):
        for old, new in replacements.items():
            value = value.replace(old, new)
        env[key] = value
    issuer = 'http://localhost:8180/realms/challengehub'
    env.update({
        'SERVER_PORT': str(port), 'PORT': str(port), 'APP_PORT': str(port),
        'KEYCLOAK_ISSUER_URI': issuer, 'KEYCLOAK_ISSUER': issuer,
        'KEYCLOAK_JWK_SET_URI': issuer + '/protocol/openid-connect/certs',
        'KEYCLOAK_JWKS_URI': issuer + '/protocol/openid-connect/certs',
        'KEYCLOAK_JWKS_URL': issuer + '/protocol/openid-connect/certs',
        'KEYCLOAK_TOKEN_URI': issuer + '/protocol/openid-connect/token',
        'MS7_MS1_TOKEN_URI': issuer + '/protocol/openid-connect/token',
        'MS6_TOKEN_URI': issuer + '/protocol/openid-connect/token',
        'CONFIG_SERVER_URL': 'http://localhost:8888',
        'SPRING_CONFIG_IMPORT': 'optional:configserver:http://localhost:8888',
        'EUREKA_SERVER': 'http://localhost:8761/eureka/',
        # Reachable by the Docker Gateway and the Docker Feign worker on macOS.
        'EUREKA_INSTANCE_HOSTNAME': 'host.docker.internal',
        'EUREKA_INSTANCE_PREFER_IP_ADDRESS': 'false',
        'INSTANCE_HOST': 'host.docker.internal',
        'DISCOVER_DEPENDENCIES': 'false',
    })
    for remote, _, remote_port in MODULES.values():
        env[remote.replace('-', '_').upper() + '_URL'] = f'http://localhost:{remote_port}'
    # Direct Feign URLs avoid Docker-only Eureka hostnames in host JVMs.
    env['SPRING_APPLICATION_JSON'] = json.dumps({'spring': {'cloud': {'openfeign': {'client': {
        'config': {n: {'url': f'http://localhost:{p}'} for n, _, p in MODULES.values()}
    }}}}})
    return env, directory


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('service', choices=MODULES)
    parser.add_argument('--env-only', action='store_true')
    args = parser.parse_args()
    env, directory = environment(args.service)
    path = ROOT / 'infrastructure' / ('.env.local.' + args.service)
    # Exclusive permissions from creation; atomic replacement on regeneration.
    import tempfile
    fd, temporary = tempfile.mkstemp(dir=path.parent, prefix='.env-local-')
    with os.fdopen(fd, 'w') as file:
        file.write('\n'.join(k + '=' + shlex.quote(v) for k, v in sorted(env.items())) + '\n')
    os.replace(temporary, path)
    if args.env_only:
        print('Local environment saved (ignored): ' + str(path))
        return
    child_env = {**os.environ, **env}
    cwd = ROOT / directory
    if args.service == 'ms5':
        python = str(cwd / '.venv/bin/python')
        subprocess.run([python, '-m', 'alembic', 'upgrade', 'head'], cwd=cwd, env=child_env, check=True)
        command = [python, '-m', 'uvicorn', 'app.main:app', '--host', '0.0.0.0', '--port', '8085']
    elif args.service == 'ms6':
        subprocess.run(['npm', 'run', 'build'], cwd=cwd, env=child_env, check=True)
        command = ['npm', 'start']
    else:
        command = ['mvn', 'spring-boot:run']
    os.chdir(cwd)
    os.execvpe(command[0], command, child_env)


if __name__ == '__main__':
    main()
