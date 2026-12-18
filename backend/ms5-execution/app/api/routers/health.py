import logging

from fastapi import APIRouter, Depends, Request
from fastapi.responses import JSONResponse
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.api.security import require_operator
from app.db.session import get_db
from app.executor.base import ExecutionLimits, TestCase
from app.models.enums import StatutTest
from app.schemas.external import Langage

router = APIRouter(tags=["Supervision"])
logger = logging.getLogger(__name__)


@router.get("/health", summary="État du service et de la base")
@router.get("/api/executions/health", include_in_schema=False)
def health(session: Session = Depends(get_db)):
    try:
        session.execute(text("SELECT 1"))
        db = "UP"
    except Exception:  # noqa: BLE001
        db = "DOWN"
    status = "UP" if db == "UP" else "DOWN"
    return JSONResponse(
        status_code=200 if status == "UP" else 503,
        content={"status": status, "components": {"db": {"status": db}}},
    )


@router.get(
    "/api/executions/test",
    summary="Test manuel du service et des runners Python/Java",
    dependencies=[Depends(require_operator)],
)
def test_service(request: Request, session: Session = Depends(get_db)):
    checks: dict[str, str] = {}
    details: dict[str, str] = {}
    try:
        session.execute(text("SELECT 1"))
        checks["db"] = "UP"
    except Exception as exc:  # noqa: BLE001
        checks["db"] = "DOWN"
        details["db"] = str(exc)[:250]

    container = request.app.state.container
    limits = ExecutionLimits(time_limit_ms=15_000, memory_limit_mb=512, max_output_chars=200)
    smoke_tests = (
        (
            "python",
            Langage.PYTHON,
            'print("MS5_OK")',
        ),
        (
            "java",
            Langage.JAVA,
            'public class Main { public static void main(String[] args) { System.out.println("MS5_OK"); } }',
        ),
    )
    for name, language, code in smoke_tests:
        try:
            result = container.executor.run_test(
                code=code,
                langage=language,
                test_case=TestCase(id=f"smoke-{name}", input="", expected_output="MS5_OK"),
                limits=limits,
            )
            checks[name] = (
                "UP"
                if result.statut is StatutTest.PASSED and (result.sortie or "").strip() == "MS5_OK"
                else "DOWN"
            )
            if checks[name] == "DOWN":
                details[name] = f"{result.statut.value}: {result.sortie or 'sortie attendue absente'}"[:250]
        except Exception as exc:  # noqa: BLE001
            logger.exception("Test de démarrage du runner %s échoué", name)
            checks[name] = "DOWN"
            details[name] = str(exc)[:250]

    overall = "UP" if all(value == "UP" for value in checks.values()) else "DOWN"
    return JSONResponse(
        status_code=200 if overall == "UP" else 503,
        content={"service": "MS5 Execution", "status": overall, "checks": checks, "details": details},
    )
