package tn.esprit.challengehub.talent.dto;

import jakarta.validation.constraints.NotNull;

public record VisibiliteRequest(@NotNull Boolean visible) {
}
