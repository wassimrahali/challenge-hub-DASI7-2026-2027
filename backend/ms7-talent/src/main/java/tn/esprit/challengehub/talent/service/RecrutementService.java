package tn.esprit.challengehub.talent.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.client.UtilisateurClient;
import tn.esprit.challengehub.talent.document.Candidature;
import tn.esprit.challengehub.talent.document.Portfolio;
import tn.esprit.challengehub.talent.dto.CandidatureRequest;
import tn.esprit.challengehub.talent.repository.CandidatureRepository;
import tn.esprit.challengehub.talent.repository.PortfolioRepository;

@Service
public class RecrutementService {

    private final CandidatureRepository candidatureRepository;
    private final PortfolioRepository portfolioRepository;
    private final UtilisateurClient utilisateurClient;
    private final MailService mailService;

    public RecrutementService(
            CandidatureRepository candidatureRepository,
            PortfolioRepository portfolioRepository,
            UtilisateurClient utilisateurClient,
            MailService mailService) {
        this.candidatureRepository = candidatureRepository;
        this.portfolioRepository = portfolioRepository;
        this.utilisateurClient = utilisateurClient;
        this.mailService = mailService;
    }

    public Candidature preselect(CandidatureRequest request) {
        Portfolio portfolio = portfolioRepository.findByUserId(request.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Le portfolio du candidat n'est pas visible"));
        if (!portfolio.isVisible()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Le portfolio du candidat n'est pas visible");
        }
        if (candidatureRepository.existsByUserIdAndHackathonId(request.userId(), request.hackathonId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce candidat est déjà présélectionné pour ce hackathon");
        }

        var candidat = utilisateurClient.getUtilisateur(request.userId());
        if (candidat.email() == null || candidat.email().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "L'adresse email du candidat est indisponible");
        }

        Candidature candidature;
        try {
            candidature = candidatureRepository.save(new Candidature(
                    request.entrepriseId(), request.userId(), request.hackathonId()));
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce candidat est déjà présélectionné pour ce hackathon", exception);
        }

        try {
            mailService.sendPreselectionEmail(candidat, request.hackathonId());
        } catch (MailException exception) {
            candidatureRepository.delete(candidature);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "L'email de présélection n'a pas pu être envoyé", exception);
        }
        return candidature;
    }
}