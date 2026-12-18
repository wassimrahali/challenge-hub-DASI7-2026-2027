import asyncio
import logging
from contextlib import asynccontextmanager, suppress

from fastapi import FastAPI

from app.api.routers import executions, health
from app.clients.ms3_problemes import ProblemesClient
from app.clients.ms4_soumissions import SoumissionsClient
from app.clients.ms6_classement import ClassementClient
from app.core import eureka
from app.core.config import get_settings
from app.core.container import Container
from app.core.errors import register_error_handlers
from app.core.logging import setup_logging
from app.db.session import SessionLocal
from app.executor.factory import create_executor
from app.tasks.rabbitmq import consume
from app.tasks.retry_scores import create_scheduler

setup_logging()
logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    container = Container(
        settings=settings,
        session_factory=SessionLocal,
        ms3=ProblemesClient(settings.ms3_url, settings),
        ms4=SoumissionsClient(settings.ms4_url, settings),
        ms6=ClassementClient(settings.ms6_url, settings),
        executor=create_executor(),
    )
    app.state.container = container

    scheduler = None
    if settings.scheduler_enabled:
        scheduler = create_scheduler(container)
        scheduler.start()

    registered = await eureka.register(settings)
    consumer = asyncio.create_task(consume(container)) if settings.rabbitmq_url else None
    logger.info("%s démarré sur le port %s", settings.app_name, settings.app_port)
    try:
        yield
    finally:
        if consumer:
            consumer.cancel()
            try:
                with suppress(asyncio.CancelledError):
                    await consumer
            except Exception:
                logger.exception("Consommateur RabbitMQ arrêté sur erreur")
        if scheduler:
            scheduler.shutdown(wait=False)
        if registered:
            await eureka.deregister()
        await container.ms3.aclose()
        await container.ms4.aclose()
        await container.ms6.aclose()


app = FastAPI(
    title="MS5 - Exécution",
    description=(
        "Exécute le code soumis contre les tests d'un problème et calcule le "
        "pourcentage de réussite. Service interne de ChallengeHub."
    ),
    version="0.1.0",
    openapi_tags=[
        {
            "name": "Évaluation MS5 seule",
            "description": (
                "Évaluation locale : le code et les cas de test sont fournis dans la requête. "
                "MS5 exécute et calcule le score sans appeler MS3, MS4 ou MS6."
            ),
        },
        {
            "name": "Évaluation MS5 avec microservices",
            "description": (
                "Flux intégré : MS5 récupère la soumission depuis MS4, les tests depuis MS3, "
                "puis envoie le statut à MS4 et le score à MS6."
            ),
        },
        {
            "name": "Résultats et historique",
            "description": "Consultation et filtrage des résultats d'exécution enregistrés dans MySQL.",
        },
        {
            "name": "Supervision",
            "description": "État de la base MySQL et test des runners Python/Java.",
        },
    ],
    lifespan=lifespan,
)
register_error_handlers(app)
app.include_router(health.router)
app.include_router(executions.router)


if __name__ == "__main__":
    import uvicorn

    s = get_settings()
    uvicorn.run("app.main:app", host=s.app_host, port=s.app_port)
