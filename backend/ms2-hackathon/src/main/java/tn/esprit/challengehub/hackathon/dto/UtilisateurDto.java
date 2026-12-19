package tn.esprit.challengehub.hackathon.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Subset of MS1's GET /api/utilisateurs/{id} response. Unknown fields are ignored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UtilisateurDto(
        String id,
        String email,
        @JsonAlias({"valide", "validated", "estValide", "valid"}) Boolean valide,
        ProfilEntreprise profilEntreprise
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProfilEntreprise(Boolean validee) {}

    /** MS1 exposes validation as profilEntreprise.validee; fall back to a top-level flag. */
    @JsonIgnore
    public Boolean estValideResolu() {
        if (valide != null) return valide;
        return profilEntreprise != null ? profilEntreprise.validee() : null;
    }
}
