package tn.esprit.challengehub.hackathon.dto;

import tn.esprit.challengehub.hackathon.entity.Inscription;

import java.time.LocalDateTime;

public record InscriptionResponse(Long id, Long equipeId, Long hackathonId, LocalDateTime dateInscription) {
    public static InscriptionResponse from(Inscription i) {
        return new InscriptionResponse(i.getId(), i.getEquipeId(), i.getHackathonId(), i.getDateInscription());
    }
}
