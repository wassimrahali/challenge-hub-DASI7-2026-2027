package tn.esprit.challengehub.talent.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CandidatureRequest(
        @jakarta.validation.constraints.NotBlank String entrepriseId,
        @jakarta.validation.constraints.NotBlank String userId,
        @NotNull @Positive Long hackathonId) {
}