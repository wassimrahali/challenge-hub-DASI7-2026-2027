import asyncio
import json
from types import SimpleNamespace

import httpx
import jwt
from cryptography.hazmat.primitives.asymmetric import rsa

from app.api import security
from app.clients import base
from app.clients.ms3_problemes import ProblemesClient
from app.clients.ms4_soumissions import SoumissionsClient
from app.core.config import Settings
from app.schemas.external import StatutSoumission
from app.tasks.rabbitmq import process_message


def test_rabbit_message_replayed_without_resending_score(env):
    client, container = env
    body = b'{"soumissionId":"s1"}'

    asyncio.run(process_message(container, body))
    asyncio.run(process_message(container, body))

    assert client.get("/api/executions/s1").json()["statut"] == "TERMINEE"
    assert len(container.ms6.scores) == 1


def test_eureka_resolves_ms3_and_reads_its_test_format(monkeypatch):
    application = SimpleNamespace(up_instances=[SimpleNamespace(homePageUrl="http://ms3:8083/")])

    def get_application(name):
        assert name == "probleme-service"
        return application

    registry = SimpleNamespace(get_application=get_application)
    monkeypatch.setattr(base, "get_client", lambda: SimpleNamespace(applications=registry))

    def respond(request):
        assert str(request.url) == "http://ms3:8083/api/problemes/42/cas-tests"
        return httpx.Response(200, json=[
            {"id": 9, "entree": "4", "sortieAttendue": "8", "visible": False}
        ])

    async def read_tests():
        client = ProblemesClient("http://unused:8083", Settings(discover_dependencies=True))
        await client.aclose()
        async with httpx.AsyncClient(transport=httpx.MockTransport(respond)) as http:
            client._http = http
            return await client.get_tests("42")

    test_case, = asyncio.run(read_tests())
    assert (test_case.id, test_case.input, test_case.output, test_case.visible) == ("9", "4", "8", False)


def test_keycloak_rejects_missing_token_wrong_audience_and_wrong_role(env, monkeypatch):
    client, container = env
    issuer = "http://keycloak/realms/challengehub"
    monkeypatch.setattr(container.settings, "keycloak_issuer", issuer)
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    monkeypatch.setattr(
        security, "signing_keys",
        lambda _: SimpleNamespace(
            get_signing_key_from_jwt=lambda _: SimpleNamespace(key=key.public_key())
        ),
    )

    def headers(roles, audience="execution-service"):
        token = jwt.encode(
            {"sub": "user-1", "iss": issuer, "aud": audience,
             "exp": 4102444800, "realm_access": {"roles": roles}},
            key,
            algorithm="RS256",
        )
        return {"Authorization": f"Bearer {token}"}

    assert client.get("/api/executions").status_code == 401
    assert client.get("/api/executions", headers=headers(["ADMIN"], "wrong")).status_code == 401
    assert client.get("/api/executions", headers=headers(["PARTICIPANT"])).status_code == 403
    assert client.get("/api/executions", headers=headers(["ADMIN"])).status_code == 200
    assert client.get("/api/executions", headers=headers(["EXECUTION_OPERATOR"])).status_code == 200

    response = client.post("/api/executions", headers=headers(["MS4"]), json={"soumissionId": "s1"})
    assert response.status_code == 202
    result = "/api/executions/s1"
    assert client.get(result, headers=headers(["PARTICIPANT"])).status_code == 403

    original = container.ms4.get_soumission

    async def get_owned_submission(submission_id):
        submission = await original(submission_id)
        return submission.model_copy(update={"participant_keycloak_id": "user-1"})

    monkeypatch.setattr(container.ms4, "get_soumission", get_owned_submission)
    assert client.get(result, headers=headers(["PARTICIPANT"])).status_code == 200


def test_execution_crud_and_redelivery_after_archive(env):
    client, container = env
    url = "/api/executions/s1"
    body = {"soumissionId": "s1"}

    assert client.post("/api/executions", json=body).status_code == 202
    assert client.patch(url, json={"note": "Vérifiée"}).json()["note"] == "Vérifiée"
    assert client.get(url).json()["note"] == "Vérifiée"
    assert client.delete(url).status_code == 204
    assert client.get(url).status_code == 404
    assert client.get("/api/executions").json() == []
    assert client.get("/api/executions/meilleures?problemeId=p1").json() == []

    asyncio.run(process_message(container, b'{"soumissionId":"s1"}'))
    assert client.get(url).status_code == 404
    assert client.post("/api/executions", json=body).status_code == 409
    assert len(container.ms6.scores) == 1


def test_result_with_score_pending_cannot_be_archived(env):
    client, container = env
    container.ms6.fail = True
    assert client.post("/api/executions", json={"soumissionId": "s1"}).status_code == 202
    assert client.delete("/api/executions/s1").status_code == 409


def test_publisher_route_accepts_only_after_publish(env):
    client, container = env
    url = "/api/executions/requests"
    body = {"soumissionId": "s1"}
    assert client.post(url, json=body).status_code == 503

    async def publish(request):
        await process_message(container, request.model_dump_json(by_alias=True).encode())

    container.publish_execution = publish
    assert client.post(url, json=body).status_code == 202
    assert client.get("/api/executions/s1").json()["statut"] == "TERMINEE"


def test_evaluate_with_ms3_and_mask_hidden_cases(env, monkeypatch):
    client, container = env
    get_tests = container.ms3.get_tests

    async def get_problem_cases(problem_id):
        assert problem_id == "2"
        return await get_tests(problem_id)

    monkeypatch.setattr(container.ms3, "get_tests", get_problem_cases)
    monkeypatch.setattr(container, "ms4", None)
    monkeypatch.setattr(container, "ms6", None)
    response = client.post("/api/executions/evaluate/2", json={"langage": "PYTHON", "code": "print(1)"})

    assert response.status_code == 200
    assert float(response.json()["pourcentage"]) == 25.0
    visible, cache = response.json()["resultats"]
    assert (visible["casDeTestId"], visible["sortie"]) == ("t1", "1")
    assert cache["visible"] is False
    assert cache["casDeTestId"] is None and cache["sortie"] is None
    assert client.get("/api/executions").json() == []


def test_ms4_internal_token_is_used_for_read_and_status_only_in_direct_mode(monkeypatch):
    original_client = httpx.AsyncClient

    async def check(feign_url, expected_token):
        requests = []

        def respond(request):
            requests.append(request)
            assert request.headers.get("X-Internal-Token") == expected_token
            if request.method == "PATCH":
                assert request.url.path == "/api/soumissions/s1/statut"
                assert json.loads(request.content) == {"statut": "EXÉCUTÉE"}
                return httpx.Response(204)
            return httpx.Response(200, json={
                "id": "s1", "code": "print(1)", "langage": "PYTHON",
                "problemeId": "2", "equipeId": "3", "hackathonId": "4",
                "participantKeycloakId": "participant-1",
            })

        def make_client(**kwargs):
            return original_client(**kwargs, transport=httpx.MockTransport(respond))

        monkeypatch.setattr(base.httpx, "AsyncClient", make_client)
        settings = Settings(feign_url=feign_url, soumission_internal_token="ms4-token",
                            feign_internal_token="feign-token")
        client = SoumissionsClient("http://ms4:8084", settings)
        try:
            submission = await client.get_soumission("s1")
            assert submission.code == "print(1)" and submission.participant_keycloak_id == "participant-1"
            await client.update_statut("s1", StatutSoumission.EXECUTEE)
        finally:
            await client.aclose()
        assert [request.method for request in requests] == ["GET", "PATCH"]
        assert all(request.headers.get("X-MS5-Internal-Token") == ("feign-token" if feign_url else None)
                   for request in requests)

    asyncio.run(check("", "ms4-token"))
    asyncio.run(check("http://execution-feign:8080", None))


def test_evaluate_and_send_score_without_ms4_and_retry(env, monkeypatch):
    from app.services.execution_service import ExecutionService
    client, container = env

    async def problem(identifier):
        return {"hackathonId": 1, "langagesAcceptes": ["PYTHON"]}

    monkeypatch.setattr(container.ms3, "get_problem", problem, raising=False)
    container.ms4 = None
    container.ms6.fail = True
    body = {"hackathonId": 1, "equipeId": 901, "langage": "PYTHON", "code": "print(1)"}
    response = client.post('/api/executions/evaluate/2/score', json=body)
    assert response.status_code == 200
    result = response.json()
    assert result['statut'] == 'TERMINEE' and result['scoreTransmis'] is False
    assert result['resultats'][1]['sortie'] is None
    container.ms6.fail = False
    with container.session_factory() as session:
        assert asyncio.run(ExecutionService(session, container).retry_pending_scores()) == 1
    assert container.ms6.scores[0].equipe_id == '901'
    assert container.ms6.scores[0].probleme_id == '2'
    body['soumissionId'] = result['soumissionId']
    assert client.post('/api/executions/evaluate/2/score', json=body).status_code == 409
    assert client.post('/api/executions/evaluate/2/score', json={**body,'hackathonId':999}).status_code == 409


def test_one_ms_and_two_ms_communication_routes(env):
    client, container = env
    calls = []

    async def get_hackathon(identifier):
        calls.append('MS2')
        return {'id': int(identifier), 'titre': 'Hack'}

    async def get_ranking(identifier):
        calls.append('MS6')
        return [{'equipeId': '901', 'rang': 1, 'totalPoints': 100}]

    container.ms2 = SimpleNamespace(get_hackathon=get_hackathon)
    container.ms6.get_ranking = get_ranking
    assert client.get('/api/executions/communications/hackathons/1').status_code == 200
    assert calls == ['MS2']
    calls.clear()
    response = client.get('/api/executions/communications/hackathons/1/classement')
    assert response.status_code == 200
    assert calls == ['MS2', 'MS6']
    assert response.json()['classement'][0]['totalPoints'] == 100


def test_failed_status_and_rabbit_notifications_are_durable_and_retried(env, monkeypatch):
    from sqlalchemy import select
    from app.models.notification import Notification
    from app.db.base import utcnow
    from app.services.notifications import dispatch

    client, container = env
    monkeypatch.setattr(container.settings, 'rabbitmq_url', 'amqp://test-only')
    original = container.ms4.update_statut

    async def down(*args):
        raise RuntimeError('MS4 unavailable')

    container.ms4.update_statut = down
    assert client.post('/api/executions', json={'soumissionId': 's1'}).status_code == 202
    assert client.get('/api/executions/s1').json()['scoreTransmis'] is True
    pending = client.get('/api/executions/communications/notifications?soumissionId=s1').json()
    assert len(pending) == 2 and all(not row['envoyee'] for row in pending)
    events = []

    async def publish(payload):
        events.append(payload)

    container.ms4.update_statut = original
    container.publish_notification = publish
    with container.session_factory() as session:
        for row in session.scalars(select(Notification)).all():
            row.prochaine_tentative = utcnow()
        session.commit()
        assert asyncio.run(dispatch(session, container)) == 2
        assert asyncio.run(dispatch(session, container)) == 0
    assert container.ms4.statuts == [('s1', 'EXÉCUTÉE')]
    assert events[0]['type'] == 'execution.completed'
    assert events[0]['eventId'] in {row['eventId'] for row in pending}
    assert 'code' not in events[0] and 'resultats' not in events[0]
    assert all(row['envoyee'] for row in client.get('/api/executions/communications/notifications').json())


def test_rerun_replaces_delayed_ms4_error_notification(env):
    client, container = env
    original_tests = container.ms3.get_tests
    original_status = container.ms4.update_statut

    async def down(*args):
        raise RuntimeError('dependency down')

    container.ms3.get_tests = down
    container.ms4.update_statut = down
    assert client.post('/api/executions', json={'soumissionId': 's1'}).status_code == 202
    assert client.get('/api/executions/s1').json()['statut'] == 'ERREUR'
    container.ms3.get_tests = original_tests
    container.ms4.update_statut = original_status
    assert client.post('/api/executions', json={'soumissionId': 's1'}).status_code == 202
    assert container.ms4.statuts == [('s1', 'EXÉCUTÉE')]
    notices = client.get('/api/executions/communications/notifications?soumissionId=s1').json()
    assert len(notices) == 1 and notices[0]['envoyee'] is True
    assert notices[0]['evenement']['statut'] == 'EXÉCUTÉE'


def test_persisted_execution_filters_context_and_ms4_source(env):
    client, container = env
    for identifier in ['s1', 's2']:
        assert client.post('/api/executions', json={'soumissionId': identifier}).status_code == 202
    response=client.get('/api/executions', params={'soumissionId':'s1','hackathonId':'h1'})
    assert response.status_code==200 and len(response.json())==1
    row=response.json()[0]
    assert row['executionId']>0 and row['creeLe']
    assert (row['problemeId'],row['equipeId'],row['hackathonId'])==('p1','e1','h1')
    assert client.get('/api/executions', params={'hackathonId':'other'}).json()==[]
    assert client.get('/api/executions/s1/soumission').json()['code']=='print(1)'
    assert client.get('/api/executions/absent/soumission').status_code==404
