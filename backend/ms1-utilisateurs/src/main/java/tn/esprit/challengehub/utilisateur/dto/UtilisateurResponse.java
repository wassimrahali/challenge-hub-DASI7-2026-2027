package tn.esprit.challengehub.utilisateur.dto;

import tn.esprit.challengehub.utilisateur.entity.ProfilEntreprise;
import tn.esprit.challengehub.utilisateur.entity.ProfilParticipant;
import tn.esprit.challengehub.utilisateur.entity.Utilisateur;

import java.time.LocalDateTime;

public record UtilisateurResponse(
        String id,
        String keycloakId,
        String nom,
        String email,
        String role,
        String statut,
        LocalDateTime creeLe,
        ProfilParticipantResponse profilParticipant,
        ProfilEntrepriseResponse profilEntreprise
) {
    public static UtilisateurResponse from(Utilisateur user) {
        ProfilParticipant participant = user.getProfilParticipant();
        ProfilEntreprise entreprise = user.getProfilEntreprise();
        return new UtilisateurResponse(
                user.getId(),
                user.getKeycloakId(),
                user.getNom(),
                user.getEmail(),
                user.getRole().name(),
                user.getStatut().name(),
                user.getCreeLe(),
                participant == null ? null : new ProfilParticipantResponse(
                        participant.getEcole(), participant.getGithubUrl(), participant.getBio()),
                entreprise == null ? null : new ProfilEntrepriseResponse(
                        entreprise.getNomEntreprise(), entreprise.getSecteur(),
                        entreprise.getSiteWeb(), entreprise.isValidee())
        );
    }

    public record ProfilParticipantResponse(String ecole, String githubUrl, String bio) { }
    public record ProfilEntrepriseResponse(
            String nomEntreprise, String secteur, String siteWeb, boolean validee) { }
}
