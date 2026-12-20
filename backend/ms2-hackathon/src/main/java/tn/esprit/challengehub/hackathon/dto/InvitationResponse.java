package tn.esprit.challengehub.hackathon.dto;

import tn.esprit.challengehub.hackathon.entity.Invitation;
import tn.esprit.challengehub.hackathon.entity.StatutInvitation;

public record InvitationResponse(Long id, Long equipeId, String utilisateurId, String email, StatutInvitation statut) {
    public static InvitationResponse from(Invitation i) {
        return new InvitationResponse(i.getId(), i.getEquipeId(), i.getUtilisateurId(), i.getEmail(), i.getStatut());
    }
}
