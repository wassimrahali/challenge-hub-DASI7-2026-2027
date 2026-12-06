package tn.esprit.challengehub.utilisateur.service;

import org.springframework.stereotype.Service;
import tn.esprit.challengehub.utilisateur.dto.UtilisateurResponse;

@Service
public class EntrepriseService {
    private final UtilisateurService utilisateurService;

    public EntrepriseService(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    public UtilisateurResponse valider(String id) {
        return utilisateurService.validerEntreprise(id);
    }
}
