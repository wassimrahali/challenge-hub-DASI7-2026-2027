package tn.esprit.challengehub.hackathon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.hackathon.entity.Inscription;

import java.util.Optional;

public interface InscriptionRepository extends JpaRepository<Inscription, Long> {

    boolean existsByEquipeIdAndHackathonId(Long equipeId, Long hackathonId);

    Optional<Inscription> findByEquipeIdAndHackathonId(Long equipeId, Long hackathonId);

    Optional<Inscription> findFirstByEquipeIdOrderByDateInscriptionDesc(Long equipeId);
}
