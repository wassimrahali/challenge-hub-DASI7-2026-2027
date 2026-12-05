
package tn.esprit.challengehub.probleme.service;
import tn.esprit.challengehub.probleme.repository.CasDeTestRepository;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.challengehub.probleme.entity.Probleme;
import tn.esprit.challengehub.probleme.dto.ProblemeRequest;
import tn.esprit.challengehub.probleme.repository.ProblemeRepository;
import tn.esprit.challengehub.probleme.client.HackathonClient;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProblemeService {
    private final CasDeTestRepository casDeTestRepository;
    private final ProblemeRepository repository;
    private final HackathonClient hackathonClient;

    public List<Probleme> getAll() {
        return repository.findAll();
    }

    public Probleme getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Probleme introuvable"));
    }

    public Probleme add(ProblemeRequest request) {

        hackathonClient.verifierHackathon(request.getHackathonId());

        Probleme probleme = new Probleme();
        remplirProbleme(probleme, request);

        return repository.save(probleme);
    }

    public Probleme update(Long id, ProblemeRequest request) {

        Probleme probleme = getById(id);

        hackathonClient.verifierHackathon(request.getHackathonId());

        remplirProbleme(probleme, request);

        return repository.save(probleme);
    }

    @Transactional
    public void delete(Long id) {

        Probleme probleme = getById(id);

        casDeTestRepository.deleteByProblemeId(id);

        repository.delete(probleme);
    }

    public List<Probleme> getByHackathon(Long hackathonId) {
        return repository.findByHackathonId(hackathonId);
    }

    private void remplirProbleme(Probleme probleme,
                                 ProblemeRequest request) {

        probleme.setTitre(request.getTitre());
        probleme.setDescription(request.getDescription());
        probleme.setDifficulte(request.getDifficulte());
        probleme.setPoints(request.getPoints());
        probleme.setLimiteTemps(request.getLimiteTemps());
        probleme.setLimiteMemoire(request.getLimiteMemoire());
        probleme.setHackathonId(request.getHackathonId());
    }
}
