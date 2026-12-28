"""Read-only checks for the presentation Swagger: real contracts, one login and usable examples."""
import json
from urllib.request import urlopen
BASE='http://localhost:8080'
def get(path):
    with urlopen(BASE+path,timeout=40) as response:return json.load(response)
spec=get('/openapi/validation.json')
assert set(spec['components']['securitySchemes'])=={'Keycloak'}
assert spec['servers'][0]['url']==BASE
assert len(spec['tags'])==6
assert spec['security']==[{'Keycloak':['openid']}]
ids=[]
for path,item in spec['paths'].items():
    for method,operation in item.items():
        assert operation['security']==spec['security'],(method,path)
        assert len(operation['tags'])==1
        ids.append(operation['operationId'])
        for parameter in operation.get('parameters',[]):
            assert not (parameter.get('name') in ['X-Internal-Token'] and parameter.get('required')),path
assert len(ids)==len(set(ids))
body=spec['paths']['/api/soumissions']['post']['requestBody']['content']['application/json']['example']
assert isinstance(body['hackathonId'],int) and isinstance(body['equipeId'],int)
assert body['langage']=='PYTHON'
assert spec['paths']['/api/classements/scores']['post']['x-internal']
assert '403' in spec['paths']['/api/classements/scores']['post']['summary']
assert 'idempotence' in spec['paths']['/api/executions/requests']['post']['description']
assert 'requeue' in spec['info']['description']

def refs(value):
    if isinstance(value,dict):
        if isinstance(value.get('$ref'),str) and value['$ref'].startswith('#/'):
            target=spec
            for segment in value['$ref'][2:].split('/'):
                target=target[segment.replace('~1','/').replace('~0','~')]
        for child in value.values():refs(child)
    elif isinstance(value,list):
        for child in value:refs(child)
refs(spec)
config=get('/v3/api-docs/swagger-config')
assert config['urls.primaryName']=='Validation - Communications'
assert len(config['urls'])==9
print(f'Validation : {len(ids)} opérations, 6 sections, Keycloak seul, exemples et références valides, sélection par défaut OK.')
