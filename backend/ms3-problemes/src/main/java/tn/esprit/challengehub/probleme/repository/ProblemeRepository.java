package tn.esprit.challengehub.probleme.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import tn.esprit.challengehub.probleme.entity.Probleme;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProblemeRepository extends JpaRepository<Probleme, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Probleme> findOneById(Long id);

    List<Probleme> findByHackathonId(Long hackathonId);
}