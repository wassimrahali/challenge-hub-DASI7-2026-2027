package tn.esprit.challengehub.talent.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.document.Candidature;
import tn.esprit.challengehub.talent.document.Portfolio;
import tn.esprit.challengehub.talent.dto.CandidatureRequest;
import tn.esprit.challengehub.talent.repository.CandidatureRepository;
import tn.esprit.challengehub.talent.repository.PortfolioRepository;

@Service
public class RecrutementService {

    private final CandidatureRepository candidatureRepository;
    private final PortfolioRepository portfolioRepository;

    public RecrutementService(
            CandidatureRepository candidatureRepository,
            PortfolioRepository portfolioRepository) {
        this.candidatureRepository = candidatureRepository;
        this.portfolioRepository = portfolioRepository;
    }

    public Candidature get(String id) {
        return candidatureRepository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Candidature introuvable"));
    }

    public java.util.List<Candidature> list(String entrepriseId) {
        return candidatureRepository.findByEntrepriseId(entrepriseId);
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

        if(portfolio.getParticipations().stream().noneMatch(p->request.hackathonId().equals(p.getHackathonId()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Participation du candidat absente de ce hackathon");
        }
        Candidature candidature=new Candidature(request.entrepriseId(), request.userId(), request.hackathonId());
        candidature.scheduleMail();
        try { candidature=candidatureRepository.save(candidature); }
        catch(DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Candidat déjà présélectionné",exception);
        }
        return candidature;
    }
}