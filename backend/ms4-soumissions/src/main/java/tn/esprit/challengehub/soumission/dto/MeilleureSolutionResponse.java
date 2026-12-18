package tn.esprit.challengehub.soumission.dto;

import tn.esprit.challengehub.soumission.document.Langage;
import tn.esprit.challengehub.soumission.document.StatutSoumission;

import java.math.BigDecimal;

public record MeilleureSolutionResponse(
        String soumissionId,
        Long problemeId,
        Long equipeId,
        Langage langage,
        String code,
        StatutSoumission statut,
        String verdict,
        BigDecimal pourcentage,
        Long dureeMs,
        String executeeLe) {
}
