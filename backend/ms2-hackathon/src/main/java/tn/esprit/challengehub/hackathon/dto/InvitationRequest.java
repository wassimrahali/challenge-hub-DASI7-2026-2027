package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record InvitationRequest(
        @Schema(description = "Id MS1 de l'utilisateur invité", example = "93ead536-90a2-4559-98f4-416aedd12e80") @NotBlank String utilisateurId
) {}
