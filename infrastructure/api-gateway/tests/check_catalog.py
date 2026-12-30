"""Read-only integration checks for the unified Swagger (standard library only)."""
import json
from urllib.request import urlopen

BASE = 'http://localhost:8080'
with urlopen(BASE+'/openapi/application.json',timeout=40) as response:
    spec=json.load(response)
assert spec['servers'][0]['url']==BASE
assert all(any(tag['name'].startswith(f'MS{i} ·') for tag in spec['tags']) for i in range(1,8))
operations=[]
for path,item in spec['paths'].items():
    for method,op in item.items():
        if method in ('get','post','put','patch','delete','head','options','trace'):
            operations.append(op)
            assert op.get('security',spec.get('security')), (method,path,'auth missing')
            assert 'servers' not in op, (method,path,'unexpected direct backend')
assert len({op['operationId'] for op in operations})==len(operations), 'duplicate operationId'
refs=[]
def walk(value):
    if isinstance(value,dict):
        for key,child in value.items():
            if key=='$ref' and isinstance(child,str) and child.startswith('#/'):
                current=spec
                for segment in child[2:].split('/'):
                    current=current[segment.replace('~1','/').replace('~0','~')]
                refs.append(child)
            walk(child)
    elif isinstance(value,list):
        for child in value: walk(child)
walk(spec)
for path,method in [('/api/soumissions/{id}/statut','patch'),('/api/executions','post'),('/api/classements/scores','post'),('/api/portfolios/participations','post')]:
    assert spec['paths'][path][method]['x-internal'] is True, (path,'internal marker missing')
assert '/api/platform/scenarios' in spec['paths']
assert spec['paths']['/api/executions/meilleures']['get']['x-internal'] is True
assert '/api/platform/services' in spec['paths']
assert '/api/platform/health/{service}' in spec['paths']
print(f'Catalogue : 7 MS, {len(operations)} opérations, {len(refs)} références résolues, identifiants uniques et routes internes signalées.')
for name,path in [('MS1','/user-service/v3/api-docs'),('MS2','/hackathon-service/v3/api-docs'),('MS3','/probleme-service/v3/api-docs'),('MS4','/soumission-service/v3/api-docs'),('MS5','/execution-service/openapi.json'),('MS6','/classement-service/openapi.json'),('MS7','/talent-service/v3/api-docs')]:
    with urlopen(BASE+path,timeout=30) as response:
        doc=json.load(response)
    assert doc.get('paths'),name
    assert doc.get('servers', [{}])[0].get('url') == '/', (name, 'Swagger must use the Gateway origin')
    for path,item in doc['paths'].items():
        assert 'servers' not in item, (name,path,'path overrides the Gateway origin')
        for method,operation in item.items():
            if method in ('get','post','put','patch','delete','head','options','trace'):
                assert 'servers' not in operation, (name,path,'operation overrides the Gateway origin')
    print(name,'documentation disponible')
