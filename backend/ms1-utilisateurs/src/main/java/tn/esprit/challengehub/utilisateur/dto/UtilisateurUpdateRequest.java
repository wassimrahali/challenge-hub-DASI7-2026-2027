package tn.esprit.challengehub.utilisateur.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UtilisateurUpdateRequest(
        @NotBlank @Size(max = 120) String nom,
        @NotBlank @Email @Size(max = 254) String email,
        @Size(max = 64) String keycloakId,
        @Size(max = 160) String nomEntreprise,
        @Size(max = 120) String secteur,
        @Size(max = 500) String siteWeb,
        @Size(max = 160) String ecole,
        @Size(max = 500) String githubUrl,
        @Size(max = 2000) String bio
) { }
