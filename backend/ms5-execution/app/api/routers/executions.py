from sqlalchemy.exc import IntegrityError

from typing import Annotated

from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, Path, Query, Response

from app.api.deps import get_container, get_execution_service
from app.api.security import has_role, identity, require_operator, require_submission_service
from app.core.container import Container
from app.core.errors import ConflictError, NotFoundError, ServiceUnavailableError
from app.models.enums import StatutExecution
from app.schemas.errors import ErrorResponse
from app.schemas.execution import (
    EvaluationOut,
    EvaluationRequest,
    EvaluationTestResult,
    ExecutionAccepted,
    ExecutionOut,
    ExecutionRequest,
    ExecutionUpdate,
    ProblemEvaluationOut,
    ProblemEvaluationRequest,
    RankedEvaluationRequest,
    ResultatTestOut,
    to_execution_out,
)
from app.schemas.external import CasDeTestDTO, SoumissionDTO
from app.services.evaluator import CodeEvaluationService
from app.services.execution_service import ExecutionService
from app.tasks.run_execution import run_execution_task

router = APIRouter(prefix="/api/executions")


@router.post(
    "",
    status_code=202,
    dependencies=[Depends(require_submission_service)],
    response_model=ExecutionAccepted,
    tags=["04 · Feign — flux complet MS4, MS3, MS6"],
    summary="Feign : exécuter une soumission existante (MS4 → MS3 → MS6)",
    description="Utiliser un soumissionId réel de MS4. Lit son code et son contexte, récupère les tests de MS3, "
    "enregistre le résultat, notifie MS4 par PATCH avec token interne puis transmet le score à MS6. "
    "Réponse 202 : lire ensuite GET /api/executions/{soumissionId}. Statut et événements RabbitMQ bénéficient d’une reprise durable.",
    responses={
        400: {"model": ErrorResponse, "description": "Corps invalide"},
        404: {"model": ErrorResponse, "description": "Soumission inconnue de MS4"},
        409: {
            "model": ErrorResponse,
            "description": "Une exécution existe déjà pour cette soumission",
        },
        503: {"model": ErrorResponse, "description": "MS4 indisponible"},
    },
)
async def lancer_execution(
    body: ExecutionRequest,
    background: BackgroundTasks,
    service: ExecutionService = Depends(get_execution_service),
    container: Container = Depends(get_container),
) -> ExecutionAccepted:
    execution, soumission = await service.accept(body.soumission_id)
    background.add_task(run_execution_task, container, body.soumission_id, soumission)
    return ExecutionAccepted(soumissionId=execution.soumission_id, statut=execution.statut)


@router.post(
    "/requests",
    status_code=202,
    dependencies=[Depends(require_submission_service)],
    response_model=ExecutionAccepted,
    tags=["05 · RabbitMQ — flux asynchrone"],
    summary="RabbitMQ → MS5 → MS4, MS3, MS6 : publier une soumission",
    description="Corps : soumissionId réel de MS4. Le 202 confirme la publication dans execution.requests, "
    "pas la fin du traitement. Le consumer lit MS4 et MS3 via Feign, exécute, notifie le statut MS4 "
    "et transmet le score MS6. Consulter le résultat et /communications/notifications. "
    "Les messages invalides/échoués sont dirigés vers execution.failed après une rediffusion.",
)
async def publier_execution(
    body: ExecutionRequest,
    container: Container = Depends(get_container),
) -> ExecutionAccepted:
    publish = container.publish_execution
    if publish is None:
        raise ServiceUnavailableError("Publisher RabbitMQ indisponible")
    await publish(body)
    return ExecutionAccepted(soumissionId=body.soumission_id, statut=StatutExecution.EN_ATTENTE)


@router.post(
    "/evaluate",
    dependencies=[Depends(require_operator)],
    response_model=EvaluationOut,
    tags=["01 · MS5 seul — code et tests fournis"],
    summary="Évaluer du code avec des tests fournis directement (sans MS3/MS4/MS6)",
)
async def evaluer_code(
    body: EvaluationRequest,
    container: Container = Depends(get_container),
) -> EvaluationOut:
    tests = [
        CasDeTestDTO(
            id=test.id,
            input=test.input,
            output=test.output,
            poids=test.poids,
            visible=True,
            tempsLimiteMs=test.temps_limite_ms,
            memoireLimiteMb=test.memoire_limite_mb,
        )
        for test in body.tests
    ]
    evaluation = await CodeEvaluationService(
        container.settings, container.executor
    ).evaluate(code=body.code, langage=body.langage, tests=tests)
    return EvaluationOut(
        verdict=evaluation.verdict,
        pourcentage=evaluation.pourcentage,
        dureeMs=evaluation.duree_ms,
        resultats=[
            EvaluationTestResult(
                casDeTestId=test.id,
                statut=run.statut,
                poids=test.poids,
                tempsMs=run.temps_ms,
                sortie=run.sortie,
            )
            for test, run in evaluation.results
        ],
    )


@router.post(
    "/evaluate/{probleme_id}",
    dependencies=[Depends(require_operator)],
    response_model=ProblemEvaluationOut,
    tags=["02 · Feign — un seul microservice"],
    summary="Évaluer du code avec les cas de test de MS3",
    description="Récupère les cas de test de MS3, exécute le code et renvoie le résultat. "
    "La réponse masque l’identifiant et la sortie des cas cachés.",
    responses={
        404: {"model": ErrorResponse, "description": "Problème introuvable dans MS3"},
        409: {"model": ErrorResponse, "description": "Le problème ne possède aucun cas de test"},
        503: {"model": ErrorResponse, "description": "MS3 indisponible"},
    },
)
async def evaluer_probleme(
    probleme_id: Annotated[int, Path(gt=0, le=9_223_372_036_854_775_807, examples=[2])],
    body: ProblemEvaluationRequest,
    container: Container = Depends(get_container),
) -> ProblemEvaluationOut:
    tests = await container.ms3.get_tests(str(probleme_id))
    if not tests:
        raise ConflictError(f"Aucun cas de test pour le problème {probleme_id}")

    evaluation = await CodeEvaluationService(
        container.settings, container.executor
    ).evaluate(code=body.code, langage=body.langage, tests=tests)
    return ProblemEvaluationOut(
        verdict=evaluation.verdict,
        pourcentage=evaluation.pourcentage,
        dureeMs=evaluation.duree_ms,
        resultats=[
            ResultatTestOut(
                casDeTestId=test.id if test.visible else None,
                statut=run.statut,
                poids=test.poids,
                tempsMs=run.temps_ms,
                visible=test.visible,
                sortie=run.sortie if test.visible else None,
            )
            for test, run in evaluation.results
        ],
    )


@router.post(
    "/evaluate/{probleme_id}/score",
    dependencies=[Depends(require_operator)],
    response_model=ExecutionOut,
    tags=["03 · Feign — plusieurs microservices"],
    summary="MS3 → MS5 → MS6 : évaluer et transmettre le score",
    description="Lit le problème et ses cas dans MS3, enregistre l’exécution et transmet "
    "le score à MS6. Un score non transmis est conservé pour le planificateur de reprise. "
    "Un identifiant de soumission est généré si soumissionId est omis.",
    responses={404: {"description": "Problème introuvable"},
               409: {"description": "Identifiant déjà utilisé ou problème incompatible"},
               503: {"description": "MS3 indisponible"}},
)
async def evaluer_et_classer(
    probleme_id: Annotated[int, Path(gt=0, le=9_223_372_036_854_775_807, examples=[2])],
    body: RankedEvaluationRequest,
    service: ExecutionService = Depends(get_execution_service),
) -> ExecutionOut:
    problem = await service.c.ms3.get_problem(str(probleme_id))
    if str(problem.get("hackathonId")) != str(body.hackathon_id):
        raise ConflictError("Le problème appartient à un autre hackathon")
    if body.langage.value not in problem.get("langagesAcceptes", ["PYTHON", "JAVA"]):
        raise ConflictError("Langage non accepté pour ce problème")
    submission = SoumissionDTO(
        id=body.soumission_id, code=body.code, langage=body.langage,
        problemeId=str(probleme_id), equipeId=str(body.equipe_id), hackathonId=str(body.hackathon_id),
    )
    try:
        execution = service.repo.create(
            soumission_id=submission.id, probleme_id=submission.probleme_id,
            equipe_id=submission.equipe_id, hackathon_id=submission.hackathon_id,
        )
        service.session.commit()
    except IntegrityError as exc:
        service.session.rollback()
        raise ConflictError("Cet identifiant de soumission possède déjà une exécution") from exc
    await service.process(submission.id, submission, notify_submission=False)
    service.session.refresh(execution)
    return to_execution_out(execution)


@router.get(
    "",
    dependencies=[Depends(require_operator)],
    response_model=list[ExecutionOut],
    tags=["06 · Résultats et notifications"],
    summary="Base MySQL : lister les exécutions enregistrées",
    description="Lecture des lignes persistées dans executions et resultat_tests. Filtrer par soumissionId, "
    "hackathonId, problemeId, equipeId ou statut. executionId est la clé locale MySQL ; soumissionId relie MS4 et MS6. "
    "Les cas cachés restent masqués. L’évaluation locale /evaluate n’enregistre pas de ligne.",
)
def lister_executions(
    soumission_id: str | None = Query(default=None, alias="soumissionId", min_length=1, max_length=64),
    hackathon_id: str | None = Query(default=None, alias="hackathonId", min_length=1, max_length=64),
    probleme_id: str | None = Query(default=None, alias="problemeId", min_length=1, max_length=64),
    equipe_id: str | None = Query(default=None, alias="equipeId", min_length=1, max_length=64),
    statut: StatutExecution | None = Query(default=None),
    limit: int = Query(default=50, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    service: ExecutionService = Depends(get_execution_service),
) -> list[ExecutionOut]:
    executions = service.repo.list_executions(
        soumission_id=soumission_id, hackathon_id=hackathon_id,
        probleme_id=probleme_id,
        equipe_id=equipe_id,
        statut=statut,
        limit=limit,
        offset=offset,
    )
    return [to_execution_out(execution) for execution in executions]


@router.get(
    "/meilleures",
    dependencies=[Depends(require_submission_service)],
    response_model=list[ExecutionOut],
    tags=["06 · Résultats et notifications"],
    summary="Meilleure exécution terminée par équipe pour un problème",
)
def lire_meilleures_executions(
    probleme_id: str = Query(alias="problemeId", min_length=1, max_length=64),
    service: ExecutionService = Depends(get_execution_service),
) -> list[ExecutionOut]:
    executions = service.repo.list_best_by_problem(probleme_id)
    return [to_execution_out(execution) for execution in executions]


@router.get(
    "/{soumission_id}",
    response_model=ExecutionOut,
    tags=["06 · Résultats et notifications"],
    summary="Base MySQL : lire l’exécution par soumissionId",
    description="Lecture du résultat persisté. Le même soumissionId permet de lire MS4 via la route /soumission et de rechercher le meilleur score MS6.",
    responses={404: {"model": ErrorResponse, "description": "Aucune exécution pour cette soumission"}},
)
async def lire_execution(
    soumission_id: str,
    claims: dict | None = Depends(identity),
    service: ExecutionService = Depends(get_execution_service),
) -> ExecutionOut:
    execution = service.repo.get_by_soumission(soumission_id)
    if execution is None:
        raise NotFoundError(f"Aucune exécution pour la soumission {soumission_id}")
    if claims is not None and not has_role(claims, "ADMIN", "EXECUTION_OPERATOR"):
        submission = await service.c.ms4.get_soumission(soumission_id)
        if submission.participant_keycloak_id != claims["sub"]:
            raise HTTPException(status_code=403, detail="Accès réservé au propriétaire")
    return to_execution_out(execution)



@router.patch(
    "/{soumission_id}",
    response_model=ExecutionOut,
    dependencies=[Depends(require_operator)],
    tags=["06 · Résultats et notifications"],
    summary="Modifier la note d’une exécution",
)
def modifier_execution(
    soumission_id: str,
    body: ExecutionUpdate,
    service: ExecutionService = Depends(get_execution_service),
) -> ExecutionOut:
    return to_execution_out(service.update_note(soumission_id, body.note))


@router.delete(
    "/{soumission_id}",
    status_code=204,
    dependencies=[Depends(require_operator)],
    tags=["06 · Résultats et notifications"],
    summary="Archiver une exécution terminée ou en erreur",
)
def supprimer_execution(
    soumission_id: str,
    service: ExecutionService = Depends(get_execution_service),
) -> Response:
    service.archive(soumission_id)
    return Response(status_code=204)


@router.get("/{soumission_id}/soumission", response_model=SoumissionDTO,
            dependencies=[Depends(require_operator)], tags=["06 · Résultats et notifications"],
            summary="MS5 → MS4 : afficher la soumission source liée à une exécution",
            description="Vérifie d’abord l’existence de l’exécution MySQL, puis lit MS4 via Feign avec le token interne. "
            "Retourne code, langage, statut, date de soumission et identifiants. La route /evaluate/{id}/score génère un identifiant local sans créer de soumission MS4 : cette lecture renverra alors 404.")
async def lire_soumission_source(soumission_id: str, service: ExecutionService = Depends(get_execution_service)):
    if service.repo.get_by_soumission(soumission_id) is None:
        raise NotFoundError("Aucune exécution enregistrée pour cette soumission")
    return await service.c.ms4.get_soumission(soumission_id)
