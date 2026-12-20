package tn.esprit.challengehub.hackathon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.hackathon.entity.Inscription;

public interface InscriptionRepository extends JpaRepository<Inscription,Long> {
    java.util.List<Inscription> findByEquipeId(Long equipeId);
    java.util.List<Inscription> findByHackathonId(Long hackathonId);
    boolean existsByHackathonIdAndEquipeId(Long hackathonId,Long equipeId);
    void deleteByEquipeId(Long equipeId);
}
