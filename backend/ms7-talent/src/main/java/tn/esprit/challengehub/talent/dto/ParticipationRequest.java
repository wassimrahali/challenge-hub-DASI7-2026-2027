package tn.esprit.challengehub.talent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record ParticipationRequest(
        @jakarta.validation.constraints.NotBlank String userId,
        @NotNull @Positive Long hackathonId,
        @NotBlank String titreHackathon,
        @Positive int rang,
        @PositiveOrZero double score,
        @PositiveOrZero int problemesResolus,
        @Positive Long equipeId) {
    public ParticipationRequest(String userId, Long hackathonId, String titreHackathon,
                                int rang, double score, int problemesResolus) {
        this(userId,hackathonId,titreHackathon,rang,score,problemesResolus,null);
    }
}