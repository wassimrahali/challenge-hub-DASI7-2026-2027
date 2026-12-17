package tn.esprit.challengehub.probleme.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "probleme_outbox", indexes = @Index(columnList = "next_attempt_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProblemeEvent {
    @Id
    private UUID id;
    @Column(nullable = false)
    private String routingKey;
    @Column(nullable = false)
    private Long problemeId;
    @Column(nullable = false)
    private Long hackathonId;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;
    private int attempts;

    public ProblemeEvent(String routingKey, Long problemeId, Long hackathonId) {
        this.id = UUID.randomUUID();
        this.routingKey = routingKey;
        this.problemeId = problemeId;
        this.hackathonId = hackathonId;
        this.createdAt = Instant.now();
        this.nextAttemptAt = createdAt;
    }

    void retryLater() {
        attempts++;
        nextAttemptAt = Instant.now().plusSeconds(5L << Math.min(attempts - 1, 6));
    }
}
