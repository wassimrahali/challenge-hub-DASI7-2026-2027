from fastapi import APIRouter, BackgroundTasks, Depends, Query

from app.api.deps import get_container, get_execution_service
from app.core.container import Container
from app.core.errors import NotFoundError
from app.models.enums import StatutExecution
from app.schemas.errors import ErrorResponse
from app.schemas.execution import (
    EvaluationOut,
    EvaluationRequest,
    EvaluationTestResult,
    ExecutionAccepted,
    ExecutionOut,
    ExecutionRequest,
    to_execution_out,
)
from app.schemas.external import CasDeTestDTO
from app.services.evaluator import CodeEvaluationService
from app.services.execution_service import ExecutionService
from app.tasks.run_execution import run_execution_task

router = APIRouter(prefix="/api/executions")


@router.post(
    "",
    status_code=202,
    response_model=ExecutionAccepted,
    tags=["Évaluation MS5 avec microservices"],
    summary="Lancer et évaluer une soumission via MS4, MS3 et MS6",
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
    "/evaluate",
    response_model=EvaluationOut,
    tags=["Évaluation MS5 seule"],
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


@router.get(
    "",
    response_model=list[ExecutionOut],
    tags=["Résultats et historique"],
    summary="Lister les exécutions avec filtres et pagination",
)
def lister_executions(
    probleme_id: str | None = Query(default=None, alias="problemeId", min_length=1, max_length=64),
    equipe_id: str | None = Query(default=None, alias="equipeId", min_length=1, max_length=64),
    statut: StatutExecution | None = Query(default=None),
    limit: int = Query(default=50, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    service: ExecutionService = Depends(get_execution_service),
) -> list[ExecutionOut]:
    executions = service.repo.list_executions(
        probleme_id=probleme_id,
        equipe_id=equipe_id,
        statut=statut,
        limit=limit,
        offset=offset,
    )
    return [to_execution_out(execution) for execution in executions]


@router.get(
    "/meilleures",
    response_model=list[ExecutionOut],
    tags=["Résultats et historique"],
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
    tags=["Résultats et historique"],
    summary="Verdict, pourcentage et résultat par test",
    responses={404: {"model": ErrorResponse, "description": "Aucune exécution pour cette soumission"}},
)
def lire_execution(
    soumission_id: str,
    service: ExecutionService = Depends(get_execution_service),
) -> ExecutionOut:
    execution = service.repo.get_by_soumission(soumission_id)
    if execution is None:
        raise NotFoundError(f"Aucune exécution pour la soumission {soumission_id}")
    return to_execution_out(execution)
