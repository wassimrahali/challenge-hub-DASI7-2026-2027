package tn.esprit.challengehub.soumission.document;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum StatutSoumission {
    EN_ATTENTE,
    EN_EXECUTION,
    EXECUTEE,
    ERREUR;

    @JsonCreator
    public static StatutSoumission fromJson(String value) {
        if ("EXÉCUTÉE".equalsIgnoreCase(value) || "EXECUTEE".equalsIgnoreCase(value)) {
            return EXECUTEE;
        }
        return value == null ? null : valueOf(value);
    }

    @JsonValue
    public String toJson() {
        return this == EXECUTEE ? "EXÉCUTÉE" : name();
    }
}