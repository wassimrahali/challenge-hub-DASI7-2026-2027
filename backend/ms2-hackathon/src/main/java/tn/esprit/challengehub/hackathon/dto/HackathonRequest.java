package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "Création ou modification d'un hackathon")
public record HackathonRequest(
        @Schema(example = "Green Coding Challenge") @NotBlank @Size(max = 200) String titre,
        @Schema(example = "Défi de 2 heures sur l'éco-conception") @Size(max = 2000) String description,
        @Schema(description = "Id MS1 de l'organisateur. Vérifié auprès de MS1 (existe, validé, même email que le JWT).",
                example = "93ead536-90a2-4559-98f4-416aedd12e80") @NotBlank String organisateurId,
        @Schema(description = "Date ISO-8601", example = "2026-12-25T10:00:00") @NotBlank String dateDebut,
        @Schema(example = "2") @NotNull @Min(1) Integer dureeHeures,
        @Schema(example = "3") @NotNull @Min(1) Integer tailleMaxEquipe,
        @Schema(example = "0") @PositiveOrZero Double prix
) {}
