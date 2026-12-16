package tn.esprit.challengehub.soumission.dto;

import tn.esprit.challengehub.soumission.document.Langage;
import tn.esprit.challengehub.soumission.document.StatutSoumission;
import tn.esprit.challengehub.soumission.document.Soumission;

import java.time.LocalDateTime;

public record SoumissionResponse(
        String id,
        Long hackathonId,
        Long problemeId,
        Long equipeId,
        Long userId,
        Langage langage,
        String code,
        LocalDateTime dateSoumission,
        StatutSoumission statut) {

    public static SoumissionResponse from(Soumission soumission) {
        return new SoumissionResponse(soumission.getId(), soumission.getHackathonId(),
                soumission.getProblemeId(), soumission.getEquipeId(), soumission.getUserId(),
                soumission.getLangage(), soumission.getCode(), soumission.getDateSoumission(),
                soumission.getStatut());
    }
}