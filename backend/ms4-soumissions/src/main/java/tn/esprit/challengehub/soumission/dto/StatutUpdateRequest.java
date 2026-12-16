package tn.esprit.challengehub.soumission.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.challengehub.soumission.document.StatutSoumission;

public record StatutUpdateRequest(@NotNull StatutSoumission statut) {
}
