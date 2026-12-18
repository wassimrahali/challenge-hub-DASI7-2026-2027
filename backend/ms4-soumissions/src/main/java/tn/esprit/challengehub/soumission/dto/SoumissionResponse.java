package tn.esprit.challengehub.soumission.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import tn.esprit.challengehub.soumission.document.Langage;
import tn.esprit.challengehub.soumission.document.StatutSoumission;
import tn.esprit.challengehub.soumission.document.Soumission;

import java.time.LocalDateTime;

public record SoumissionResponse(
        String id,
        @JsonProperty("hackathonId") @JsonSerialize(using = ToStringSerializer.class) Long hackathonId,
        @JsonProperty("problemeId") @JsonSerialize(using = ToStringSerializer.class) Long problemeId,
        @JsonProperty("equipeId") @JsonSerialize(using = ToStringSerializer.class) Long equipeId,
        Long userId,
        String participantKeycloakId,
        Langage langage,
        String code,
        LocalDateTime dateSoumission,
        StatutSoumission statut) {

    public static SoumissionResponse from(Soumission soumission) {
        return new SoumissionResponse(soumission.getId(), soumission.getHackathonId(),
                soumission.getProblemeId(), soumission.getEquipeId(), soumission.getUserId(),
                soumission.getParticipantKeycloakId(),
                soumission.getLangage(), soumission.getCode(), soumission.getDateSoumission(),
                soumission.getStatut());
    }
}