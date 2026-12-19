package tn.esprit.challengehub.hackathon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.hackathon.entity.Membre;

public interface MembreRepository extends JpaRepository<Membre, Long> {

    boolean existsByEquipeIdAndUtilisateurId(Long equipeId, String utilisateurId);

    boolean existsByEquipeIdAndEmailIgnoreCase(Long equipeId, String email);
}
