
package tn.esprit.challengehub.probleme.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.probleme.entity.Probleme;
import tn.esprit.challengehub.probleme.repository.ProblemeRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProblemeService {

    private final ProblemeRepository repository;

    // Afficher tous les problemes
    public List<Probleme> getAll() {
        return repository.findAll();
    }

    // Rechercher un probleme par ID
    public Probleme getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Probleme introuvable"));
    }

    // Ajouter un probleme
    public Probleme add(Probleme probleme) {
        probleme.setId(null);
        return repository.save(probleme);
    }

    // Modifier un probleme
    public Probleme update(Long id, Probleme probleme) {
        Probleme existing = getById(id);

        existing.setTitre(probleme.getTitre());
        existing.setDescription(probleme.getDescription());
        existing.setDifficulte(probleme.getDifficulte());
        existing.setPoints(probleme.getPoints());
        existing.setLimiteTemps(probleme.getLimiteTemps());
        existing.setLimiteMemoire(probleme.getLimiteMemoire());
        existing.setHackathonId(probleme.getHackathonId());

        return repository.save(existing);
    }

    // Supprimer un probleme
    public void delete(Long id) {
        repository.delete(getById(id));
    }

    // Rechercher les problemes par hackathon
    public List<Probleme> getByHackathon(Long hackathonId) {
        return repository.findByHackathonId(hackathonId);
    }
}
