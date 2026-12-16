package tn.esprit.challengehub.soumission.dto;

import java.time.Instant;

public record ApiError(Instant timestamp, int status, String error, String message) {
}
