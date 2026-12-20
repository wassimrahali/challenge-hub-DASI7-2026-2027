package tn.esprit.challengehub.hackathon;

import org.junit.jupiter.api.Test;
import tn.esprit.challengehub.hackathon.entity.StatutHackathon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tn.esprit.challengehub.hackathon.entity.StatutHackathon.*;

class StatutHackathonTest {

    @Test
    void transitionsValides() {
        assertTrue(BROUILLON.peutPasserA(INSCRIPTIONS_OUVERTES));
        assertTrue(INSCRIPTIONS_OUVERTES.peutPasserA(EN_COURS));
        assertTrue(EN_COURS.peutPasserA(CLOTURE));
    }

    @Test
    void transitionsInvalides() {
        assertFalse(INSCRIPTIONS_OUVERTES.peutPasserA(CLOTURE));
        assertFalse(BROUILLON.peutPasserA(EN_COURS));
        assertFalse(CLOTURE.peutPasserA(BROUILLON));
        assertFalse(BROUILLON.peutPasserA(BROUILLON));
        assertFalse(BROUILLON.peutPasserA((StatutHackathon) null));
    }
}
