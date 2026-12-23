package tn.esprit.challengehub.hackathon.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.challengehub.hackathon.dto.EquipeRequest;
import tn.esprit.challengehub.hackathon.dto.EquipeResponse;
import tn.esprit.challengehub.hackathon.dto.EquipeResponse.MembreResponse;
import tn.esprit.challengehub.hackathon.dto.InvitationRequest;
import tn.esprit.challengehub.hackathon.dto.InvitationResponse;
import tn.esprit.challengehub.hackathon.service.EquipeService;

@RestController
@RequestMapping("/api/equipes")
@Tag(name = "Equipes")
public class EquipeController {

    private final EquipeService service;

    public EquipeController(EquipeService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PARTICIPANT','ADMIN')")
    @Operation(summary = "Créer une équipe (le créateur devient chef d'équipe)")
    @ApiResponse(responseCode = "201", description = "Équipe créée")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    public EquipeResponse creer(@Valid @RequestBody EquipeRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.creer(request, jwt);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PARTICIPANT','ADMIN','ORGANISATEUR','MS4','MS6')")
    @Operation(summary = "Détail d'une équipe")
    @ApiResponse(responseCode = "200", description = "Équipe")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "404", description = "Équipe introuvable")
    public EquipeResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/{id}/membres")
    @PreAuthorize("hasAnyRole('MS4','MS6')")
    @Operation(summary = "Lister les membres d'une équipe (interne : MS4 et MS6)",
            description = "Retourne l'UUID MS1, le sujet Keycloak, l'email et le rôle CHEF ou MEMBRE.")
    @ApiResponse(responseCode = "200", description = "Membres de l'équipe")
    @ApiResponse(responseCode = "403", description = "Rôle de service requis")
    @ApiResponse(responseCode = "404", description = "Équipe introuvable")
    public java.util.List<MembreResponse> membres(@PathVariable Long id) {
        return service.findMembers(id);
    }

    @PostMapping("/{id}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PARTICIPANT','ADMIN')")
    @Operation(summary = "Inviter un membre (chef d'équipe)",
            description = "Vérifie auprès de MS1 que l'utilisateur existe.")
    @ApiResponse(responseCode = "201", description = "Invitation créée")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "Pas le chef d'équipe")
    @ApiResponse(responseCode = "404", description = "Équipe ou utilisateur introuvable")
    @ApiResponse(responseCode = "409", description = "Déjà membre ou déjà invité")
    @ApiResponse(responseCode = "503", description = "MS1 indisponible")
    public InvitationResponse inviter(@PathVariable Long id,
                                      @Valid @RequestBody InvitationRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return service.inviter(id, request, jwt);
    }

    @PostMapping("/{id}/invitations/{invitationId}/accepter")
    @PreAuthorize("hasAnyRole('PARTICIPANT','ADMIN')")
    @Operation(summary = "Accepter une invitation (utilisateur invité)")
    @ApiResponse(responseCode = "200", description = "Invitation acceptée, équipe mise à jour")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "Invitation destinée à un autre utilisateur")
    @ApiResponse(responseCode = "404", description = "Invitation introuvable")
    @ApiResponse(responseCode = "409", description = "Invitation déjà traitée")
    public EquipeResponse accepter(@PathVariable Long id,
                                   @PathVariable Long invitationId,
                                   @AuthenticationPrincipal Jwt jwt) {
        return service.accepter(id, invitationId, jwt);
    }
}
