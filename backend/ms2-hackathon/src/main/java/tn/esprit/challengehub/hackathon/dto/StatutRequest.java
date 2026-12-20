package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import tn.esprit.challengehub.hackathon.entity.StatutHackathon;

@Schema(description = "Changement de statut. Transitions : BROUILLON -> INSCRIPTIONS_OUVERTES -> EN_COURS -> CLOTURE. Toute autre transition renvoie 409.")
public record StatutRequest(
        @Schema(example = "INSCRIPTIONS_OUVERTES") @NotNull StatutHackathon statut
) {}
