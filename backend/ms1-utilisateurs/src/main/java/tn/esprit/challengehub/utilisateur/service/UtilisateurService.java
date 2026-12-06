package tn.esprit.challengehub.utilisateur.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.challengehub.utilisateur.dto.InscriptionRequest;
import tn.esprit.challengehub.utilisateur.dto.UtilisateurResponse;
import tn.esprit.challengehub.utilisateur.dto.UtilisateurUpdateRequest;
import tn.esprit.challengehub.utilisateur.entity.ProfilEntreprise;
import tn.esprit.challengehub.utilisateur.entity.ProfilParticipant;
import tn.esprit.challengehub.utilisateur.entity.Role;
import tn.esprit.challengehub.utilisateur.entity.StatutCompte;
import tn.esprit.challengehub.utilisateur.entity.Utilisateur;
import tn.esprit.challengehub.utilisateur.exception.DuplicateResourceException;
import tn.esprit.challengehub.utilisateur.exception.ResourceNotFoundException;
import tn.esprit.challengehub.utilisateur.repository.UtilisateurRepository;

import java.util.List;

@Service
public class UtilisateurService {
    private final UtilisateurRepository repository;

    public UtilisateurService(UtilisateurRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public UtilisateurResponse inscrire(InscriptionRequest request) {
        if (repository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("Un compte utilise déjà cet email");
        }

        if (request.role() == Role.ORGANISATEUR
                && (request.nomEntreprise() == null || request.nomEntreprise().isBlank())) {
            throw new IllegalArgumentException("nomEntreprise est obligatoire pour un organisateur");
        }

        Utilisateur user = new Utilisateur();
        user.setNom(request.nom().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setKeycloakId(blankToNull(request.keycloakId()));
        user.setRole(request.role());
        user.setStatut(request.role() == Role.ORGANISATEUR
                ? StatutCompte.EN_ATTENTE : StatutCompte.ACTIF);

        if (request.role() == Role.PARTICIPANT) {
            ProfilParticipant profil = new ProfilParticipant();
            profil.setUtilisateur(user);
            profil.setEcole(blankToNull(request.ecole()));
            profil.setGithubUrl(blankToNull(request.githubUrl()));
            profil.setBio(blankToNull(request.bio()));
            user.setProfilParticipant(profil);
        } else if (request.role() == Role.ORGANISATEUR) {
            ProfilEntreprise profil = new ProfilEntreprise();
            profil.setUtilisateur(user);
            profil.setNomEntreprise(request.nomEntreprise().trim());
            profil.setSecteur(blankToNull(request.secteur()));
            profil.setSiteWeb(blankToNull(request.siteWeb()));
            profil.setValidee(false);
            user.setProfilEntreprise(profil);
        }

        try {
            return UtilisateurResponse.from(repository.save(user));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Email ou identifiant Keycloak déjà utilisé");
        }
    }

    @Transactional(readOnly = true)
    public UtilisateurResponse lire(String id) {
        return UtilisateurResponse.from(repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur introuvable : " + id)));
    }

    @Transactional(readOnly = true)
    public List<UtilisateurResponse> lister() {
        return repository.findAll().stream().map(UtilisateurResponse::from).toList();
    }

    @Transactional
    public UtilisateurResponse modifier(String id, UtilisateurUpdateRequest request) {
        Utilisateur user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur introuvable : " + id));

        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateResourceException("Un autre compte utilise déjà cet email");
        }

        user.setNom(request.nom().trim());
        user.setEmail(email);
        user.setKeycloakId(blankToNull(request.keycloakId()));

        if (user.getRole() == Role.PARTICIPANT) {
            ProfilParticipant profil = user.getProfilParticipant();
            if (profil == null) {
                profil = new ProfilParticipant();
                profil.setUtilisateur(user);
                user.setProfilParticipant(profil);
            }
            profil.setEcole(blankToNull(request.ecole()));
            profil.setGithubUrl(blankToNull(request.githubUrl()));
            profil.setBio(blankToNull(request.bio()));
        } else if (user.getRole() == Role.ORGANISATEUR) {
            if (request.nomEntreprise() == null || request.nomEntreprise().isBlank()) {
                throw new IllegalArgumentException(
                        "nomEntreprise est obligatoire pour un organisateur");
            }
            ProfilEntreprise profil = user.getProfilEntreprise();
            if (profil == null) {
                profil = new ProfilEntreprise();
                profil.setUtilisateur(user);
                profil.setValidee(false);
                user.setProfilEntreprise(profil);
            }
            profil.setNomEntreprise(request.nomEntreprise().trim());
            profil.setSecteur(blankToNull(request.secteur()));
            profil.setSiteWeb(blankToNull(request.siteWeb()));
        }

        try {
            return UtilisateurResponse.from(repository.save(user));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Email ou identifiant Keycloak déjà utilisé");
        }
    }

    @Transactional
    public void supprimer(String id) {
        Utilisateur user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur introuvable : " + id));
        repository.delete(user);
    }

    @Transactional
    public UtilisateurResponse validerEntreprise(String id) {
        Utilisateur user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur introuvable : " + id));
        if (user.getRole() != Role.ORGANISATEUR || user.getProfilEntreprise() == null) {
            throw new IllegalArgumentException("L'utilisateur n'a pas de profil entreprise");
        }
        user.getProfilEntreprise().setValidee(true);
        user.setStatut(StatutCompte.ACTIF);
        return UtilisateurResponse.from(user);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
