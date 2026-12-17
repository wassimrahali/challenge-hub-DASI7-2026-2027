package tn.esprit.challengehub.probleme.messaging;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "challengehub.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class ProblemeRetryScheduler {
    private final ProblemeEventRepository events;
    private final ProblemeEventPublisher publisher;

    @Scheduled(fixedDelayString = "${challengehub.outbox.retry-delay-ms:5000}")
    public void publishPendingEvents() {
        for (ProblemeEvent event : events.findTop10ByNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(Instant.now())) {
            publisher.publish(event.getId());
        }
    }
}
