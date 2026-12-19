package tn.esprit.challengehub.hackathon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Format d'erreur commun à tous les endpoints")
public record ErreurResponse(
        @Schema(example = "2026-12-19T19:34:07Z") Instant timestamp,
        @Schema(example = "409") int status,
        @Schema(example = "Transition interdite : INSCRIPTIONS_OUVERTES -> CLOTURE") String message,
        @Schema(example = "/api/hackathons/3/statut") String path
) {
    public static ErreurResponse of(int status, String message, String path) {
        return new ErreurResponse(Instant.now(), status, message, path);
    }
}
