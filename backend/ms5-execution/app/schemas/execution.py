"""Contrats de l'API d'exécution (JSON en camelCase, comme les autres services)."""
from datetime import datetime
from decimal import Decimal
from uuid import uuid4

from pydantic import BaseModel, ConfigDict, Field

from app.models.enums import StatutExecution, StatutTest, Verdict
from app.schemas.external import Langage


class ExecutionRequest(BaseModel):
    """Corps de POST /api/executions."""

    soumission_id: str = Field(
        alias="soumissionId", min_length=1, max_length=64, examples=["ID_REEL_MS4"]
    )

    model_config = ConfigDict(populate_by_name=True)


class ExecutionUpdate(BaseModel):
    note: str | None = Field(max_length=500)


class ExecutionAccepted(BaseModel):
    """Réponse 202 : le traitement continue en arrière-plan."""

    soumission_id: str = Field(alias="soumissionId")
    statut: StatutExecution

    model_config = ConfigDict(populate_by_name=True)


class ResultatTestOut(BaseModel):
    """Résultat d'un test. Pour un test caché, seuls le statut, le poids et le temps sont exposés."""

    cas_de_test_id: str | None = Field(alias="casDeTestId")
    statut: StatutTest
    poids: int
    temps_ms: int = Field(alias="tempsMs")
    visible: bool
    sortie: str | None = None

    model_config = ConfigDict(populate_by_name=True)


class ExecutionOut(BaseModel):
    """Réponse de GET /api/executions/{soumissionId}."""

    soumission_id: str = Field(alias="soumissionId")
    execution_id: int = Field(alias="executionId")
    probleme_id: str = Field(alias="problemeId")
    equipe_id: str = Field(alias="equipeId")
    hackathon_id: str = Field(alias="hackathonId")
    cree_le: datetime = Field(alias="creeLe")
    statut: StatutExecution
    verdict: Verdict | None = None
    pourcentage: Decimal
    duree_ms: int | None = Field(default=None, alias="dureeMs")
    executee_le: datetime | None = Field(default=None, alias="executeeLe")
    score_transmis: bool = Field(alias="scoreTransmis")
    message_erreur: str | None = Field(default=None, alias="messageErreur")
    note: str | None = None
    resultats: list[ResultatTestOut] = []

    model_config = ConfigDict(populate_by_name=True)


class EvaluationTestCase(BaseModel):
    """Cas de test fourni directement pour une évaluation locale de MS5."""

    id: str = Field(min_length=1, max_length=64)
    input: str = Field(default="", max_length=20_000)
    output: str = Field(max_length=20_000)
    poids: int = Field(default=1, ge=1, le=1_000)
    temps_limite_ms: int | None = Field(default=None, alias="tempsLimiteMs", ge=50, le=15_000)
    memoire_limite_mb: int | None = Field(default=None, alias="memoireLimiteMb", ge=64, le=512)

    model_config = ConfigDict(populate_by_name=True)


class ProblemEvaluationRequest(BaseModel):
    """Code à évaluer avec les cas de test récupérés depuis MS3."""

    code: str = Field(min_length=1, max_length=100_000, examples=["a, b = map(int, input().split())\nprint(a + b)"])
    langage: Langage = Field(examples=["PYTHON"])

    model_config = ConfigDict(populate_by_name=True)


class RankedEvaluationRequest(ProblemEvaluationRequest):
    hackathon_id: int = Field(alias="hackathonId", examples=[1], gt=0, le=9_223_372_036_854_775_807)
    equipe_id: int = Field(alias="equipeId", examples=[901], gt=0, le=9_223_372_036_854_775_807)
    soumission_id: str = Field(default_factory=lambda: "swagger-" + uuid4().hex,
                               alias="soumissionId", min_length=1, max_length=64)
    model_config = ConfigDict(populate_by_name=True, json_schema_extra={"example": {
        "hackathonId": 1, "equipeId": 901, "langage": "PYTHON",
        "code": "a, b = map(int, input().split())\nprint(a + b)"
    }})


class EvaluationRequest(ProblemEvaluationRequest):
    """Code et tests inline, sans dépendre de MS3 ou MS4."""

    tests: list[EvaluationTestCase] = Field(min_length=1, max_length=100)


class EvaluationTestResult(BaseModel):
    cas_de_test_id: str = Field(alias="casDeTestId")
    statut: StatutTest
    poids: int
    temps_ms: int = Field(alias="tempsMs")
    sortie: str | None = None

    model_config = ConfigDict(populate_by_name=True)


class EvaluationSummaryOut(BaseModel):
    verdict: Verdict
    pourcentage: Decimal
    duree_ms: int = Field(alias="dureeMs")

    model_config = ConfigDict(populate_by_name=True)


class EvaluationOut(EvaluationSummaryOut):
    resultats: list[EvaluationTestResult]


class ProblemEvaluationOut(EvaluationSummaryOut):
    resultats: list[ResultatTestOut]


def to_execution_out(execution) -> ExecutionOut:
    """Convertit une entité Execution en réponse, en masquant les tests cachés."""
    resultats = [
        ResultatTestOut(
            casDeTestId=r.cas_de_test_id if r.visible else None,
            statut=r.statut,
            poids=r.poids,
            tempsMs=r.temps_ms,
            visible=r.visible,
            sortie=r.sortie_tronquee if r.visible else None,
        )
        for r in execution.resultats
    ]
    return ExecutionOut(
        soumissionId=execution.soumission_id,
        executionId=execution.id, problemeId=execution.probleme_id,
        equipeId=execution.equipe_id, hackathonId=execution.hackathon_id, creeLe=execution.cree_le,
        statut=execution.statut,
        verdict=execution.verdict,
        pourcentage=execution.pourcentage,
        dureeMs=execution.duree_ms,
        executeeLe=execution.executee_le,
        scoreTransmis=execution.score_transmis,
        messageErreur=execution.message_erreur,
        note=execution.note,
        resultats=resultats,
    )
