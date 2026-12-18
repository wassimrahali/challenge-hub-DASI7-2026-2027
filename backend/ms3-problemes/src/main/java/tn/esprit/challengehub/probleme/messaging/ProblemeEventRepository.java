package tn.esprit.challengehub.probleme.messaging;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ProblemeEventRepository extends JpaRepository<ProblemeEvent, UUID> {
    List<ProblemeEvent> findTop10ByNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProblemeEvent> findOneById(UUID id);
}
