package tn.esprit.challengehub.hackathon.service;

import org.springframework.stereotype.Service;
import tn.esprit.challengehub.hackathon.dto.HackathonRequest;
import tn.esprit.challengehub.hackathon.entity.Hackathon;
import tn.esprit.challengehub.hackathon.repository.HackathonRepository;

import java.util.List;

@Service
public class HackathonService {

    private final HackathonRepository repository;
    private final OrganisateurAccess access;
    private final CompetitionService competitions;

    public HackathonService(HackathonRepository repository, OrganisateurAccess access, CompetitionService competitions) {
        this.repository = repository;
        this.access=access;this.competitions=competitions;
    }

    @org.springframework.transaction.annotation.Transactional
    public Hackathon create(HackathonRequest request) {
        access.verify(request.organisateurId());
        Hackathon hackathon = new Hackathon();
        applyRequest(hackathon, request);
        return repository.save(hackathon);
    }

    public List<Hackathon> findAll() {
        return repository.findAll();
    }

    public Hackathon findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Hackathon not found: " + id));
    }

    @org.springframework.transaction.annotation.Transactional
    public Hackathon update(Long id, HackathonRequest request) {
        Hackathon hackathon = repository.lockById(id).orElseThrow(()->new IllegalArgumentException("Hackathon introuvable"));
        access.verify(hackathon.getOrganisateurId());
        access.verify(request.organisateurId());
        if(hackathon.getStatut()==tn.esprit.challengehub.hackathon.entity.StatutHackathon.CLOTURE)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Hackathon clôturé");
        applyRequest(hackathon, request);
        return repository.save(hackathon);
    }

    @org.springframework.transaction.annotation.Transactional
    public void delete(Long id) {
        var hackathon=repository.lockById(id).orElseThrow(()->new IllegalArgumentException("Hackathon introuvable"));
        access.verify(hackathon.getOrganisateurId());
        if(hackathon.getStatut()==tn.esprit.challengehub.hackathon.entity.StatutHackathon.CLOTURE)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Hackathon clôturé : historique conservé");
        competitions.removeForHackathon(id);
        repository.delete(hackathon);
    }

    private void applyRequest(Hackathon hackathon, HackathonRequest request) {
        hackathon.setTitre(request.titre());
        hackathon.setDescription(request.description());
        hackathon.setOrganisateurId(request.organisateurId());
        hackathon.setDateDebut(request.dateDebut());
        hackathon.setDureeHeures(request.dureeHeures());
        hackathon.setTailleMaxEquipe(request.tailleMaxEquipe());
        hackathon.setPrix(request.prix());
    }
}
