
package tn.esprit.challengehub.probleme.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.challengehub.probleme.entity.CasDeTest;
import tn.esprit.challengehub.probleme.entity.Probleme;
import tn.esprit.challengehub.probleme.dto.CasDeTestRequest;
import tn.esprit.challengehub.probleme.repository.CasDeTestRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CasDeTestService {

    private final CasDeTestRepository repository;
    private final ProblemeService problemeService;

    // Afficher les cas de test d'un probleme
    public List<CasDeTest> getByProbleme(Long problemeId) {
        problemeService.getById(problemeId);
        return repository.findByProblemeId(problemeId);
    }

    // Rechercher un cas de test
    public CasDeTest getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cas de test introuvable"));
    }

    // Ajouter un cas de test
    public CasDeTest add(Long problemeId, CasDeTestRequest request) {

        Probleme probleme = problemeService.getById(problemeId);

        CasDeTest cas = new CasDeTest();
        cas.setEntree(request.getEntree());
        cas.setSortieAttendue(request.getSortieAttendue());
        cas.setVisible(request.isVisible());
        cas.setProbleme(probleme);

        return repository.save(cas);
    }

    // Modifier un cas de test
    public CasDeTest update(Long id, CasDeTestRequest request) {

        CasDeTest cas = getById(id);

        cas.setEntree(request.getEntree());
        cas.setSortieAttendue(request.getSortieAttendue());
        cas.setVisible(request.isVisible());

        return repository.save(cas);
    }

    // Supprimer un cas de test
    public void delete(Long id) {
        repository.delete(getById(id));
    }
}
