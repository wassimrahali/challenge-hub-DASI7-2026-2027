package tn.esprit.challengehub.hackathon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.hackathon.entity.Equipe;

public interface EquipeRepository extends JpaRepository<Equipe,Long> {
    java.util.List<Equipe> findByHackathonId(Long hackathonId);
}
