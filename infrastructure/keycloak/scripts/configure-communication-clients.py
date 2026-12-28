"""Configure local service clients without printing credentials or resetting users.
Run with Python + httpx: python infrastructure/keycloak/scripts/configure-communication-clients.py
Reads admin credentials from the ignored infrastructure/.env.
"""
import json
import os
import secrets
from pathlib import Path
import tempfile
import httpx

ROOT = Path(__file__).resolve().parents[3]
ENV = ROOT / 'infrastructure/.env'
values = {}
for line in ENV.read_text().splitlines():
    if '=' in line and not line.lstrip().startswith('#'):
        key, value = line.split('=', 1)
        values[key.strip()] = value.strip().strip('\"\'')

def save_env(updates):
    rows = ENV.read_text().splitlines()
    for key, value in updates.items():
        rows = [row for row in rows if not row.startswith(key + '=')]
        rows.append(key + '=' + value)
    fd, name = tempfile.mkstemp(dir=ENV.parent, prefix='.env-')
    try:
        os.fchmod(fd, 0o600)
        with os.fdopen(fd, 'w') as output:
            output.write('\n'.join(rows) + '\n')
        os.replace(name, ENV)
    finally:
        if os.path.exists(name): os.unlink(name)

with httpx.Client(base_url='http://localhost:8180', timeout=15) as admin:
    token = admin.post('/realms/master/protocol/openid-connect/token', data={
        'grant_type': 'password', 'client_id': 'admin-cli',
        'username': values['KEYCLOAK_ADMIN'], 'password': values['KEYCLOAK_ADMIN_PASSWORD']})
    token.raise_for_status()
    admin.headers['Authorization'] = 'Bearer ' + token.json()['access_token']
    base = '/admin/realms/challengehub'
    def get_client(client_id):
        response = admin.get(base + '/clients', params={'clientId': client_id})
        response.raise_for_status()
        return next((c for c in response.json() if c['clientId'] == client_id), None)
    client = get_client('talent-ms1')
    if client is None:
        response = admin.post(base + '/clients', json={
            'clientId': 'talent-ms1', 'name': 'MS7 to MS1 service account', 'protocol': 'openid-connect',
            'enabled': True, 'publicClient': False, 'serviceAccountsEnabled': True,
            'standardFlowEnabled': False, 'directAccessGrantsEnabled': False,
            'implicitFlowEnabled': False, 'fullScopeAllowed': False,
            'defaultClientScopes': [], 'optionalClientScopes': []})
        response.raise_for_status()
        client = get_client('talent-ms1')
    # Add the explicit audiences from the committed realm; preserve existing client configuration.
    export = json.loads((ROOT / 'infrastructure/keycloak/realm-export/challengehub-realm.json').read_text())
    if get_client('ms4-execution-client') is None:
        definition = next(c for c in export['clients'] if c['clientId'] == 'ms4-execution-client')
        definition = {**definition, 'secret': secrets.token_urlsafe(32), 'fullScopeAllowed': False}
        response = admin.post(base + '/clients', json=definition)
        response.raise_for_status()
    # This account may only carry the existing MS4 service role, never an administrator role.
    ms4 = get_client('ms4-execution-client')
    response = admin.get(base + '/roles/MS4')
    if response.status_code == 404:
        created = admin.post(base + '/roles', json={'name': 'MS4', 'description': 'Soumission service account'})
        created.raise_for_status()
        response = admin.get(base + '/roles/MS4')
    response.raise_for_status()
    ms4_role = response.json()
    response = admin.post(base + '/clients/' + ms4['id'] + '/scope-mappings/realm', json=[ms4_role])
    response.raise_for_status()
    response = admin.get(base + '/clients/' + ms4['id'] + '/service-account-user')
    response.raise_for_status()
    service_user = response.json()['id']
    response = admin.post(base + '/users/' + service_user + '/role-mappings/realm', json=[ms4_role])
    response.raise_for_status()
    desired = {c['clientId']: c.get('protocolMappers', []) for c in export['clients']}
    desired['talent-ms1'] = [{'name': 'audience-user-service', 'protocol': 'openid-connect',
        'protocolMapper': 'oidc-audience-mapper', 'config': {'included.client.audience': 'user-service',
        'id.token.claim': 'false', 'access.token.claim': 'true'}}]
    for client_id in ['challengehub-swagger', 'execution-swagger', 'talent-swagger',
                      'ms4-execution-client', 'classement-service', 'talent-ms1']:
        current = get_client(client_id)
        if current is None: continue
        uri = base + '/clients/' + current['id'] + '/protocol-mappers/models'
        response = admin.get(uri); response.raise_for_status()
        existing = {m['name']: m for m in response.json()}
        for mapper in desired.get(client_id, []):
            if mapper.get('protocolMapper') != 'oidc-audience-mapper': continue
            previous = existing.get(mapper['name'])
            if previous is None:
                response = admin.post(uri, json=mapper)
            else:
                response = admin.put(uri + '/' + previous['id'], json={**mapper, 'id': previous['id']})
            response.raise_for_status()
    updates = {}
    for client_id, variable in [('talent-ms1', 'MS7_MS1_CLIENT_SECRET'),
                                ('ms4-execution-client', 'MS4_EXECUTION_CLIENT_SECRET')]:
        current = get_client(client_id)
        if current is None: raise RuntimeError('Client absent: ' + client_id)
        response = admin.get(base + '/clients/' + current['id'] + '/client-secret')
        response.raise_for_status()
        updates[variable] = response.json()['value']
    save_env(updates)
    print('Clients de communication configurés ; secrets enregistrés dans .env (non affichés).')
