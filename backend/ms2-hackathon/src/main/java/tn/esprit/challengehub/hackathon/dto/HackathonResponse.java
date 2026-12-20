package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.challengehub.hackathon.entity.Hackathon;
import tn.esprit.challengehub.hackathon.entity.StatutHackathon;

@Schema(description = "Hackathon. Appelé aussi par MS3, MS4 et MS6 (organisateurId et statut).")
public record HackathonResponse(
        Long id,
        String titre,
        String description,
        String organisateurId,
        @Schema(description = "Keycloak subject de l'organisateur") String organisateurSub,
        StatutHackathon statut,
        String dateDebut,
        Integer dureeHeures,
        Integer tailleMaxEquipe,
        Double prix
) {
    public static HackathonResponse from(Hackathon h) {
        return new HackathonResponse(h.getId(), h.getTitre(), h.getDescription(), h.getOrganisateurId(),
                h.getOrganisateurSub(), h.getStatut(), h.getDateDebut(), h.getDureeHeures(),
                h.getTailleMaxEquipe(), h.getPrix());
    }
}
