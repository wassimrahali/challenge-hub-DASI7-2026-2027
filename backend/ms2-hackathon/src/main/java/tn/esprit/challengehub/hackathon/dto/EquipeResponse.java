package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.challengehub.hackathon.entity.Equipe;

import java.util.List;

public record EquipeResponse(
        Long id,
        String nom,
        @Schema(description = "Keycloak subject du chef d'équipe") String chefId,
        List<MembreResponse> membres
) {
    public record MembreResponse(String utilisateurId, String email, String sub, String role) {}

    public static EquipeResponse from(Equipe e) {
        return new EquipeResponse(e.getId(), e.getNom(), e.getChefSub(),
                e.getMembres().stream()
                        .map(m -> new MembreResponse(m.getUtilisateurId(), m.getEmail(), m.getSub(),
                                m.getSub() != null && m.getSub().equals(e.getChefSub()) ? "CHEF" : "MEMBRE"))
                        .toList());
    }
}
