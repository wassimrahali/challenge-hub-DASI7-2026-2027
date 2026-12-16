package tn.esprit.challengehub.soumission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.esprit.challengehub.soumission.document.Langage;

public record SoumissionRequest(
        @NotNull @Positive Long hackathonId,
        @NotNull @Positive Long problemeId,
        @NotNull @Positive Long equipeId,
        @NotNull Langage langage,
        @NotBlank @Size(max = 100_000) String code) {
}