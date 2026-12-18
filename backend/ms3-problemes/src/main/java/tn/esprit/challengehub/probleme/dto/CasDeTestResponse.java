package tn.esprit.challengehub.probleme.dto;

import tn.esprit.challengehub.probleme.entity.CasDeTest;

public record CasDeTestResponse(
        Long id, String entree, String sortieAttendue, boolean visible, int poids,
        Integer tempsLimiteMs, Integer memoireLimiteMb) {
    public static CasDeTestResponse from(CasDeTest test) {
        var probleme = test.getProbleme();
        return new CasDeTestResponse(test.getId(), test.getEntree(), test.getSortieAttendue(), test.isVisible(),
                test.getPoids(), probleme.getLimiteTemps(), probleme.getLimiteMemoire());
    }
}
