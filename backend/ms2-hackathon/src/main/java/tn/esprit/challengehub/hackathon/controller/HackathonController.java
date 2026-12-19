package tn.esprit.challengehub.hackathon.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.challengehub.hackathon.dto.HackathonRequest;
import tn.esprit.challengehub.hackathon.dto.HackathonResponse;
import tn.esprit.challengehub.hackathon.dto.StatutRequest;
import tn.esprit.challengehub.hackathon.service.HackathonService;

import java.util.List;

@RestController
@RequestMapping("/api/hackathons")
@Tag(name = "Hackathons")
public class HackathonController {

    private final HackathonService service;

    public HackathonController(HackathonService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ORGANISATEUR')")
    @Operation(summary = "Créer un hackathon (ORGANISATEUR)",
            description = "Vérifie auprès de MS1 que l'organisateur existe, est validé et correspond à l'utilisateur connecté. "
                    + "Le hackathon est créé en BROUILLON.")
    @ApiResponse(responseCode = "201", description = "Hackathon créé")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou organisateur non validé")
    @ApiResponse(responseCode = "503", description = "MS1 indisponible : création refusée, réessayez dans un instant")
    public HackathonResponse create(@Valid @RequestBody HackathonRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, jwt);
    }

    @GetMapping
    @Operation(summary = "Lister les hackathons")
    @ApiResponse(responseCode = "200", description = "Liste")
    public List<HackathonResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un hackathon (interne : appelé aussi par MS3, MS4 et MS6)",
            description = "organisateurId sert aux contrôles de propriété (MS3, MS6) ; statut sert à MS4 pour vérifier que le hackathon est EN_COURS.")
    @ApiResponse(responseCode = "200", description = "Hackathon")
    @ApiResponse(responseCode = "404", description = "Hackathon introuvable")
    public HackathonResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANISATEUR','ADMIN')")
    @Operation(summary = "Modifier un hackathon (propriétaire ou ADMIN)")
    @ApiResponse(responseCode = "200", description = "Hackathon modifié")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "Pas le propriétaire")
    @ApiResponse(responseCode = "404", description = "Hackathon introuvable")
    public HackathonResponse update(@PathVariable Long id,
                                    @Valid @RequestBody HackathonRequest request,
                                    @AuthenticationPrincipal Jwt jwt) {
        return service.update(id, request, jwt);
    }

    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasAnyRole('ORGANISATEUR','ADMIN')")
    @Operation(summary = "Changer le statut (propriétaire ou ADMIN)",
            description = "Cycle : BROUILLON -> INSCRIPTIONS_OUVERTES -> EN_COURS -> CLOTURE. Toute autre transition renvoie 409.")
    @ApiResponse(responseCode = "200", description = "Statut modifié")
    @ApiResponse(responseCode = "400", description = "Statut invalide")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "Pas le propriétaire")
    @ApiResponse(responseCode = "404", description = "Hackathon introuvable")
    @ApiResponse(responseCode = "409", description = "Transition interdite")
    public HackathonResponse changerStatut(@PathVariable Long id,
                                           @Valid @RequestBody StatutRequest request,
                                           @AuthenticationPrincipal Jwt jwt) {
        return service.changerStatut(id, request.statut(), jwt);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ORGANISATEUR','ADMIN')")
    @Operation(summary = "Supprimer un hackathon (propriétaire ou ADMIN)")
    @ApiResponse(responseCode = "204", description = "Supprimé")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "Pas le propriétaire")
    @ApiResponse(responseCode = "404", description = "Hackathon introuvable")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, jwt);
    }
}
