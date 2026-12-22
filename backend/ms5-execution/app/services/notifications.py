"""Résultat et notifications sont persistés dans la même transaction MySQL."""
import logging
from datetime import timedelta

from sqlalchemy import select

from app.db.base import utcnow
from app.models.notification import Notification
from app.schemas.external import StatutSoumission

logger = logging.getLogger(__name__)


def schedule(session, container, execution, statut, notify_submission):
    if notify_submission:
        pending = session.scalar(select(Notification).where(
            Notification.soumission_id == execution.soumission_id,
            Notification.destination == "MS4", Notification.envoyee.is_(False),
        ).with_for_update())
        if pending is None:
            session.add(Notification(soumission_id=execution.soumission_id, destination="MS4",
                                     payload={"statut": statut.value}))
        else:
            # A successful rerun replaces a delayed error status rather than replaying it later.
            pending.payload = {"statut": statut.value}
            pending.prochaine_tentative = utcnow()
    if container.settings.rabbitmq_url:
        session.add(Notification(soumission_id=execution.soumission_id, destination="RABBITMQ", payload={
            "type": "execution.completed" if statut is StatutSoumission.EXECUTEE else "execution.failed",
            "soumissionId": execution.soumission_id, "problemeId": execution.probleme_id,
            "hackathonId": execution.hackathon_id, "equipeId": execution.equipe_id,
            "verdict": execution.verdict.value if execution.verdict else None,
            "pourcentage": str(execution.pourcentage), "occurredAt": utcnow().isoformat() + "Z",
        }))


async def dispatch(session, container, soumission_id=None):
    query = select(Notification).where(Notification.envoyee.is_(False),
                                       Notification.prochaine_tentative <= utcnow())
    if soumission_id is not None:
        query = query.where(Notification.soumission_id == soumission_id)
    # Lock held through delivery: competing workers cannot publish the same row together.
    rows = session.scalars(query.order_by(Notification.cree_le).limit(50)
                          .with_for_update(skip_locked=True)).all()
    sent = 0
    for row in rows:
        row.tentatives += 1
        try:
            if row.destination == "MS4":
                await container.ms4.update_statut(row.soumission_id, StatutSoumission(row.payload["statut"]))
            else:
                if container.publish_notification is None:
                    raise RuntimeError("RabbitMQ indisponible")
                await container.publish_notification({**row.payload, "eventId": row.id})
        except Exception as exc:
            row.prochaine_tentative = utcnow() + timedelta(seconds=min(300, 5 * 2 ** min(row.tentatives, 6)))
            logger.warning("Notification %s vers %s reportée (%s)", row.id, row.destination, type(exc).__name__)
        else:
            row.envoyee = True
            sent += 1
    session.commit()
    return sent
