package tn.esprit.challengehub.probleme.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.probleme.dto.CasDeTestRequest;
import tn.esprit.challengehub.probleme.dto.CasDeTestResponse;
import tn.esprit.challengehub.probleme.entity.CasDeTest;
import tn.esprit.challengehub.probleme.repository.CasDeTestRepository;

@Service
@RequiredArgsConstructor
public class CasDeTestService {
    private final CasDeTestRepository repository;
    private final ProblemeService problemes;
    private final HackathonAccess access;

    @Transactional(readOnly = true)
    public List<CasDeTestResponse> getByProbleme(Long problemeId) {
        access.verifyTestRead(problemes.getById(problemeId).getHackathonId());
        return repository.findByProblemeIdOrderByIdAsc(problemeId).stream().map(CasDeTestResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CasDeTestResponse> getExemples(Long problemeId) {
        problemes.getById(problemeId);
        return repository.findByProblemeIdAndVisibleTrueOrderByIdAsc(problemeId)
                .stream().map(CasDeTestResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CasDeTestResponse read(Long id) {
        CasDeTest cas = getById(id);
        access.verifyTestRead(cas.getProbleme().getHackathonId());
        return CasDeTestResponse.from(cas);
    }

    @Transactional
    public CasDeTestResponse add(Long problemeId, CasDeTestRequest request) {
        var probleme = problemes.lockById(problemeId);
        access.verifyWrite(probleme.getHackathonId());
        CasDeTest cas = new CasDeTest();
        cas.setProbleme(probleme);
        fill(cas, request);
        return CasDeTestResponse.from(repository.save(cas));
    }

    @Transactional
    public CasDeTestResponse update(Long id, CasDeTestRequest request) {
        CasDeTest cas = getById(id);
        var probleme = problemes.lockById(cas.getProbleme().getId());
        access.verifyWrite(probleme.getHackathonId());
        fill(cas, request);
        return CasDeTestResponse.from(cas);
    }

    @Transactional
    public void delete(Long id) {
        CasDeTest cas = getById(id);
        var probleme = problemes.lockById(cas.getProbleme().getId());
        access.verifyWrite(probleme.getHackathonId());
        repository.delete(cas);
    }

    private CasDeTest getById(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Cas de test introuvable"));
    }

    private void fill(CasDeTest cas, CasDeTestRequest request) {
        cas.setEntree(request.getEntree());
        cas.setSortieAttendue(request.getSortieAttendue());
        cas.setVisible(request.isVisible());
        if (request.getPoids() != null) {
            cas.setPoids(request.getPoids());
        }
    }
}
