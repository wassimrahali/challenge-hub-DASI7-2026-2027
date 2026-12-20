package tn.esprit.challengehub.hackathon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.hackathon.entity.Invitation;
import tn.esprit.challengehub.hackathon.entity.StatutInvitation;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {

    boolean existsByEquipeIdAndUtilisateurIdAndStatut(Long equipeId, String utilisateurId, StatutInvitation statut);
}
