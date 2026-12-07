package tn.esprit.challengehub.talent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record ParticipationRequest(
        @NotNull @Positive Long userId,
        @NotNull @Positive Long hackathonId,
        @NotBlank String titreHackathon,
        @Positive int rang,
        @PositiveOrZero double score,
        @PositiveOrZero int problemesResolus) {
}