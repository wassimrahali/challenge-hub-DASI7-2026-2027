package tn.esprit.challengehub.probleme.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.probleme.dto.ProblemeRequest;
import tn.esprit.challengehub.probleme.entity.Probleme;
import tn.esprit.challengehub.probleme.messaging.ProblemeEvent;
import tn.esprit.challengehub.probleme.messaging.ProblemeEventRepository;
import tn.esprit.challengehub.probleme.repository.CasDeTestRepository;
import tn.esprit.challengehub.probleme.repository.ProblemeRepository;

@Service
@RequiredArgsConstructor
public class ProblemeService {
    private final CasDeTestRepository casDeTestRepository;
    private final ProblemeRepository repository;
    private final HackathonAccess access;
    private final ProblemeEventRepository events;

    public List<Probleme> getAll() {
        return repository.findAll();
    }

    public Probleme getById(Long id) {
        return repository.findById(id).orElseThrow(ProblemeService::notFound);
    }

    Probleme lockById(Long id) {
        return repository.findOneById(id).orElseThrow(ProblemeService::notFound);
    }

    @Transactional
    public Probleme add(ProblemeRequest request) {
        access.verifyWrite(request.getHackathonId());
        Probleme probleme = new Probleme();
        remplirProbleme(probleme, request);
        repository.save(probleme);
        recordEvent("problem.created", probleme);
        return probleme;
    }

    @Transactional
    public Probleme update(Long id, ProblemeRequest request) {
        Probleme probleme = lockById(id);
        access.verifyWrite(probleme.getHackathonId());
        if (!probleme.getHackathonId().equals(request.getHackathonId())) {
            access.verifyWrite(request.getHackathonId());
        }
        remplirProbleme(probleme, request);
        recordEvent("problem.updated", probleme);
        return probleme;
    }

    @Transactional
    public void delete(Long id) {
        Probleme probleme = lockById(id);
        access.verifyWrite(probleme.getHackathonId());
        casDeTestRepository.deleteByProblemeId(id);
        repository.delete(probleme);
        recordEvent("problem.deleted", probleme);
    }

    public List<Probleme> getByHackathon(Long hackathonId) {
        return repository.findByHackathonId(hackathonId);
    }

    private void recordEvent(String routingKey, Probleme probleme) {
        events.save(new ProblemeEvent(routingKey, probleme.getId(), probleme.getHackathonId()));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Problème introuvable");
    }

    private void remplirProbleme(Probleme probleme, ProblemeRequest request) {
        probleme.setTitre(request.getTitre());
        probleme.setDescription(request.getDescription());
        probleme.setDifficulte(request.getDifficulte());
        probleme.setPoints(request.getPoints());
        if (request.getLangagesAcceptes() != null) {
            if (request.getLangagesAcceptes().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un langage accepté est requis");
            }
            probleme.setLangagesAcceptes(new java.util.ArrayList<>(request.getLangagesAcceptes().stream().distinct().toList()));
        }
        probleme.setLimiteTemps(request.getLimiteTemps());
        probleme.setLimiteMemoire(request.getLimiteMemoire());
        probleme.setHackathonId(request.getHackathonId());
    }
}
