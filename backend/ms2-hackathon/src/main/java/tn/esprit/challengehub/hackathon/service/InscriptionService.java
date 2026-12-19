package tn.esprit.challengehub.hackathon.service;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.challengehub.hackathon.dto.InscriptionRequest;
import tn.esprit.challengehub.hackathon.dto.InscriptionResponse;
import tn.esprit.challengehub.hackathon.entity.Equipe;
import tn.esprit.challengehub.hackathon.entity.Hackathon;
import tn.esprit.challengehub.hackathon.entity.Inscription;
import tn.esprit.challengehub.hackathon.entity.StatutHackathon;
import tn.esprit.challengehub.hackathon.exception.ConflictException;
import tn.esprit.challengehub.hackathon.exception.ForbiddenException;
import tn.esprit.challengehub.hackathon.exception.NotFoundException;
import tn.esprit.challengehub.hackathon.repository.EquipeRepository;
import tn.esprit.challengehub.hackathon.repository.HackathonRepository;
import tn.esprit.challengehub.hackathon.repository.InscriptionRepository;

@Service
public class InscriptionService {

    private final InscriptionRepository inscriptionRepository;
    private final EquipeRepository equipeRepository;
    private final HackathonRepository hackathonRepository;

    public InscriptionService(InscriptionRepository inscriptionRepository,
                              EquipeRepository equipeRepository,
                              HackathonRepository hackathonRepository) {
        this.inscriptionRepository = inscriptionRepository;
        this.equipeRepository = equipeRepository;
        this.hackathonRepository = hackathonRepository;
    }

    /** Order of checks: 404 (team, hackathon) -> 403 (not leader) -> 409 (duplicate, not open, team too big). */
    @Transactional
    public InscriptionResponse inscrire(InscriptionRequest request, Jwt jwt) {
        Equipe equipe = equipeRepository.findById(request.equipeId())
                .orElseThrow(() -> new NotFoundException("Équipe introuvable : " + request.equipeId()));
        Hackathon hackathon = hackathonRepository.findById(request.hackathonId())
                .orElseThrow(() -> new NotFoundException("Hackathon introuvable : " + request.hackathonId()));

        if (!jwt.getSubject().equals(equipe.getChefSub())) {
            throw new ForbiddenException("Seul le chef d'équipe peut inscrire l'équipe");
        }
        if (inscriptionRepository.existsByEquipeIdAndHackathonId(equipe.getId(), hackathon.getId())) {
            throw new ConflictException("Équipe déjà inscrite à ce hackathon");
        }
        if (hackathon.getStatut() != StatutHackathon.INSCRIPTIONS_OUVERTES) {
            throw new ConflictException("Les inscriptions ne sont pas ouvertes (statut : " + hackathon.getStatut() + ")");
        }
        Integer max = hackathon.getTailleMaxEquipe();
        if (max != null && equipe.getMembres().size() > max) {
            throw new ConflictException("Équipe trop grande : " + equipe.getMembres().size() + " membres, maximum " + max);
        }

        Inscription inscription = new Inscription();
        inscription.setEquipeId(equipe.getId());
        inscription.setHackathonId(hackathon.getId());
        return InscriptionResponse.from(inscriptionRepository.save(inscription));
    }

    /** Internal (MS4). Without hackathonId, returns the team's latest registration. */
    @Transactional(readOnly = true)
    public InscriptionResponse trouver(Long equipeId, Long hackathonId) {
        var found = hackathonId != null
                ? inscriptionRepository.findByEquipeIdAndHackathonId(equipeId, hackathonId)
                : inscriptionRepository.findFirstByEquipeIdOrderByDateInscriptionDesc(equipeId);
        return found.map(InscriptionResponse::from)
                .orElseThrow(() -> new NotFoundException("Aucune inscription pour l'équipe " + equipeId));
    }
}
