package tn.esprit.challengehub.hackathon.entity;

/** Lifecycle: BROUILLON -> INSCRIPTIONS_OUVERTES -> EN_COURS -> CLOTURE. */
public enum StatutHackathon {
    BROUILLON,
    INSCRIPTIONS_OUVERTES,
    EN_COURS,
    CLOTURE;

    public StatutHackathon suivant() {
        return switch (this) {
            case BROUILLON -> INSCRIPTIONS_OUVERTES;
            case INSCRIPTIONS_OUVERTES -> EN_COURS;
            case EN_COURS -> CLOTURE;
            case CLOTURE -> null;
        };
    }

    public boolean peutPasserA(StatutHackathon cible) {
        return cible != null && cible == suivant();
    }
}
