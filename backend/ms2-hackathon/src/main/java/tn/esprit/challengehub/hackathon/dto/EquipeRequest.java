package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EquipeRequest(
        @Schema(example = "Les Écolos") @NotBlank @Size(max = 100) String nom
) {}
