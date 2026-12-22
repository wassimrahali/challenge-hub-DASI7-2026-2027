"""Publication et consommation des demandes d’exécution sur RabbitMQ."""
import asyncio
import logging
import json

from pydantic import ValidationError

from app.core.container import Container
from app.core.errors import ConflictError, ServiceUnavailableError
from app.models import StatutExecution
from app.schemas.execution import ExecutionRequest
from app.services.execution_service import ExecutionService

logger = logging.getLogger(__name__)
EXCHANGE = "challengehub.submissions"
ROUTING_KEY = "submission.created"


async def process_message(container: Container, body: bytes) -> None:
    request = ExecutionRequest.model_validate_json(body)
    submission_id = request.soumission_id
    with container.session_factory() as session:
        service = ExecutionService(session, container)
        existing = service.repo.get_by_soumission(submission_id, include_deleted=True)
        if existing is not None and existing.supprimee_le is not None:
            return
        if existing is None:
            try:
                _, submission = await service.accept(submission_id)
            except ConflictError:
                session.rollback()
                submission = await container.ms4.get_soumission(submission_id)
        elif existing.statut is StatutExecution.EN_ATTENTE:
            submission = await container.ms4.get_soumission(submission_id)
        else:
            return
        await service.process(submission_id, submission, broker_delivery=True)


async def consume(container: Container) -> None:
    import aio_pika
    from aio_pika.exceptions import AMQPException, ChannelInvalidStateError
    from pamqp.commands import Basic
    from yarl import URL

    connection = aio_pika.RobustConnection(
        URL(container.settings.rabbitmq_url), fail_fast=False, reconnect_interval=5
    )
    async with connection:
        await connection.connect(timeout=5)
        channel = await connection.channel(publisher_confirms=True, on_return_raises=True)
        await channel.set_qos(prefetch_count=1)
        exchange = await channel.declare_exchange(EXCHANGE, aio_pika.ExchangeType.DIRECT, durable=True)
        queue = await channel.declare_queue(
            "execution.requests",
            durable=True,
            arguments={
                "x-dead-letter-exchange": "",
                "x-dead-letter-routing-key": "execution.failed",
            },
        )
        await channel.declare_queue("execution.failed", durable=True)
        await queue.bind(exchange, routing_key=ROUTING_KEY)
        logger.info("Consommateur RabbitMQ prêt sur %s", queue.name)

        async def publish(body: ExecutionRequest) -> None:
            message = aio_pika.Message(
                body.model_dump_json(by_alias=True).encode(),
                delivery_mode=aio_pika.DeliveryMode.PERSISTENT,
                content_type="application/json",
                message_id=body.soumission_id,
            )
            try:
                confirmation = await asyncio.wait_for(
                    exchange.publish(message, routing_key=ROUTING_KEY, mandatory=True), timeout=5
                )
            except (AMQPException, ChannelInvalidStateError, ConnectionError, TimeoutError) as exc:
                raise ServiceUnavailableError("Publication RabbitMQ indisponible") from exc
            if not isinstance(confirmation, Basic.Ack):
                raise ServiceUnavailableError("Publication RabbitMQ non confirmée")

        events = await channel.declare_exchange("challengehub.executions", aio_pika.ExchangeType.TOPIC, durable=True)
        notifications = await channel.declare_queue("execution.notifications", durable=True)
        await notifications.bind(events, routing_key="execution.*")

        async def publish_notification(payload: dict) -> None:
            confirmation = await asyncio.wait_for(events.publish(aio_pika.Message(
                json.dumps(payload).encode(), content_type="application/json",
                delivery_mode=aio_pika.DeliveryMode.PERSISTENT, message_id=payload["eventId"],
            ), routing_key=payload["type"], mandatory=True), timeout=5)
            if not isinstance(confirmation, Basic.Ack):
                raise ServiceUnavailableError("Notification RabbitMQ non confirmée")

        container.publish_notification = publish_notification
        container.publish_execution = publish
        try:
            async with queue.iterator() as messages:
                async for message in messages:
                    try:
                        try:
                            await process_message(container, message.body)
                        except ValidationError:
                            logger.warning("Format du message d'exécution invalide")
                            await message.reject(requeue=False)
                        except Exception:
                            logger.exception("Échec du traitement du message d'exécution")
                            if not message.redelivered:
                                await asyncio.sleep(5)
                            await message.reject(requeue=not message.redelivered)
                        else:
                            await message.ack()
                    except (ChannelInvalidStateError, ConnectionError):
                        logger.warning("Canal RabbitMQ fermé avant confirmation du message")
        finally:
            container.publish_execution = None
            container.publish_notification = None
