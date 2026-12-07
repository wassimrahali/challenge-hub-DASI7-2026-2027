package tn.esprit.challengehub.talent.dto;

import tn.esprit.challengehub.talent.document.Participation;

import java.util.List;

public record CandidatResponse(
        Long userId,
        List<String> badges,
        List<String> competences,
        Participation participation) {
}
