package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record InscriptionRequest(
        @Schema(example = "1") @NotNull Long equipeId,
        @Schema(example = "3") @NotNull Long hackathonId
) {}
