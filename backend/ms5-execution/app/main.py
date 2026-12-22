import asyncio
import logging
from contextlib import asynccontextmanager, suppress

from fastapi import FastAPI

from app.api.routers import executions, health, communications
from app.clients.ms2_hackathons import HackathonsClient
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
        ms2=HackathonsClient(settings.ms2_url, settings),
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
        await container.ms2.aclose()
        await container.ms3.aclose()
        await container.ms4.aclose()
        await container.ms6.aclose()


app = FastAPI(
    title="MS5 - Exécution",
    description=(
        "## Parcours de test\n"
        "1. **Authorize** : JWT Keycloak (ADMIN ou EXECUTION_OPERATOR).\n"
        "2. **MS5 seul** : code + tests fournis, aucune communication distante.\n"
        "3. **Feign, un MS** : MS2 (hackathon) ou MS3 (tests du problème).\n"
        "4. **Feign, plusieurs MS** : MS2 + MS6 (lecture), ou MS3 + MS6 (évaluation + score).\n"
        "5. **Flux complet** : soumission réelle MS4 → tests MS3 → statut MS4 + score MS6.\n"
        "6. **RabbitMQ** : même flux complet, déclenché par un message asynchrone.\n\n"
        "Les cas cachés restent masqués. Les notifications de statut MS4 et événements RabbitMQ "
        "sont persistés dans MySQL et repris après une panne. Les scores MS6 ont leur propre reprise. "
        "Utiliser des identifiants existants ; les exemples ne créent pas les données des autres MS."
    ),
    version="1.1.0",
    swagger_ui_parameters={"docExpansion": "none", "displayRequestDuration": True, "filter": True},
    swagger_ui_init_oauth={"clientId": "execution-swagger", "usePkceWithAuthorizationCodeGrant": True},
    openapi_tags=[
        {"name": "01 · MS5 seul — code et tests fournis", "description": "Sans autre MS. Ne persiste pas le résultat."},
        {"name": "02 · Feign — un seul microservice", "description": "Choisir MS2 ou MS3 : chaque route n’appelle qu’un MS."},
        {"name": "03 · Feign — plusieurs microservices", "description": "MS2 + MS6 en lecture, ou MS3 + MS6 pour exécuter et classer."},
        {"name": "04 · Feign — flux complet MS4, MS3, MS6", "description": "Soumission existante, lecture du code, évaluation, statut et score."},
        {"name": "05 · RabbitMQ — flux asynchrone", "description": "Publisher + consumer execution.requests ; événements execution.completed/failed."},
        {"name": "06 · Résultats et notifications", "description": "Résultats MySQL, CRUD et suivi des notifications sortantes."},
        {"name": "Supervision", "description": "MySQL et runners Python/Java."},
    ],
    lifespan=lifespan,
)
register_error_handlers(app)
app.include_router(health.router)
app.include_router(communications.router)
app.include_router(executions.router)


def documented_openapi():
    if app.openapi_schema is None:
        from fastapi.openapi.utils import get_openapi
        schema = get_openapi(title=app.title, version=app.version, description=app.description,
                             routes=app.routes, tags=app.openapi_tags)
        for path in schema["paths"].values():
            for operation in path.values():
                if isinstance(operation, dict) and operation.get("security"):
                    for code, description in [("401", "JWT absent, expiré ou invalide"),
                                              ("403", "Rôle ou propriétaire non autorisé")]:
                        operation.setdefault("responses", {}).setdefault(code, {"description": description})
        app.openapi_schema = schema
    return app.openapi_schema


app.openapi = documented_openapi


if __name__ == "__main__":
    import uvicorn

    s = get_settings()
    uvicorn.run("app.main:app", host=s.app_host, port=s.app_port)
