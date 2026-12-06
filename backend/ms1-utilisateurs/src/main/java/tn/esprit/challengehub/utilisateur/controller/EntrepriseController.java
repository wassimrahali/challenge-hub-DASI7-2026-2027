package tn.esprit.challengehub.utilisateur.controller;

import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.challengehub.utilisateur.dto.UtilisateurResponse;
import tn.esprit.challengehub.utilisateur.service.EntrepriseService;

@RestController
@RequestMapping("/api/entreprises")
public class EntrepriseController {
    private final EntrepriseService service;

    public EntrepriseController(EntrepriseService service) {
        this.service = service;
    }

    @PatchMapping("/{id}/validation")
    public UtilisateurResponse valider(@PathVariable String id) {
        return service.valider(id);
    }
}
