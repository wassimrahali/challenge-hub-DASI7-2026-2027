from typing import Annotated

from fastapi import APIRouter, Depends, Path, Query
from sqlalchemy import select

from app.api.deps import get_container, get_execution_service
from app.api.security import require_operator
from app.core.container import Container
from app.core.errors import ServiceUnavailableError
from app.models.notification import Notification
from app.services.execution_service import ExecutionService

router = APIRouter(prefix="/api/executions/communications", dependencies=[Depends(require_operator)])
PositiveId = Annotated[int, Path(gt=0, le=9_223_372_036_854_775_807, examples=[1])]


@router.get("/hackathons/{hackathon_id}", tags=["02 · Feign — un seul microservice"],
            summary="MS5 → MS2 : consulter le hackathon",
            description="Un seul MS appelé. OpenFeign découvre hackathon-service dans Eureka et lit GET /api/hackathons/{id}. Aucun score ni soumission modifiés.")
async def hackathon(hackathon_id: PositiveId, container: Container = Depends(get_container)):
    if container.ms2 is None:
        raise ServiceUnavailableError("Client MS2 non configuré")
    return await container.ms2.get_hackathon(str(hackathon_id))


@router.get("/hackathons/{hackathon_id}/classement", tags=["03 · Feign — plusieurs microservices"],
            summary="MS5 → MS2 + MS6 : contexte et classement",
            description="Deux MS appelés : lit d’abord le hackathon dans MS2, puis son classement dans MS6 via OpenFeign/Eureka. Aucun corps JSON, aucune écriture.")
async def contexte(hackathon_id: PositiveId, container: Container = Depends(get_container)):
    metadata = await hackathon(hackathon_id, container)
    ranking = await container.ms6.get_ranking(str(hackathon_id))
    return {"hackathon": metadata, "classement": ranking, "servicesAppeles": ["MS2", "MS6"]}


@router.get("/notifications", tags=["06 · Résultats et notifications"],
            summary="Vérifier les notifications de statut MS4 et les événements RabbitMQ",
            description="envoyee=true signifie PATCH MS4 réussi ou publication confirmée par RabbitMQ. "
            "Cela ne prouve pas qu’un consommateur externe a lu l’événement. Reprise automatique des éléments en attente.")
def notifications(soumission_id: str | None = Query(None, alias="soumissionId", max_length=64),
                  limit: int = Query(50, ge=1, le=100), service: ExecutionService = Depends(get_execution_service)):
    query = select(Notification)
    if soumission_id:
        query = query.where(Notification.soumission_id == soumission_id)
    rows = service.session.scalars(query.order_by(Notification.cree_le.desc()).limit(limit)).all()
    return [{"eventId": row.id, "soumissionId": row.soumission_id, "destination": row.destination,
             "envoyee": row.envoyee, "tentatives": row.tentatives, "creeLe": row.cree_le,
             "prochaineTentative": row.prochaine_tentative if not row.envoyee else None,
             "evenement": row.payload} for row in rows]
