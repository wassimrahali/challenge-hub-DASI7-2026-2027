package tn.esprit.challengehub.probleme.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProblemeEventPublisher {
    public static final String EXCHANGE = "challengehub.problems";
    public static final String QUEUE = "problemes.events";

    private final ProblemeEventRepository events;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;

    @Transactional
    public void publish(UUID id) {
        ProblemeEvent event = events.findOneById(id).orElse(null);
        if (event == null || event.getNextAttemptAt().isAfter(Instant.now())) {
            return;
        }
        try {
            EventBody body = new EventBody(id, event.getRoutingKey(), event.getProblemeId(),
                    event.getHackathonId(), event.getCreatedAt());
            CorrelationData confirmation = new CorrelationData(id.toString());
            rabbit.send(EXCHANGE, event.getRoutingKey(), MessageBuilder
                    .withBody(json.writeValueAsBytes(body))
                    .setContentType("application/json")
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .setMessageId(id.toString())
                    .build(), confirmation);
            var result = confirmation.getFuture().get(3, TimeUnit.SECONDS);
            if (!result.isAck() || confirmation.getReturned() != null) {
                throw new IllegalStateException("Publication RabbitMQ non confirmée ou non routée");
            }
            events.delete(event);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            event.retryLater();
        } catch (Exception exception) {
            event.retryLater();
            log.warn("Publication de l’événement {} reportée à {}", id, event.getNextAttemptAt(), exception);
        }
    }

    private record EventBody(UUID eventId, String type, Long problemeId, Long hackathonId, Instant occurredAt) {}
}
