package tn.esprit.challengehub.talent.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CandidatureRequest(
        @NotNull @Positive Long entrepriseId,
        @NotNull @Positive Long userId,
        @NotNull @Positive Long hackathonId) {
}