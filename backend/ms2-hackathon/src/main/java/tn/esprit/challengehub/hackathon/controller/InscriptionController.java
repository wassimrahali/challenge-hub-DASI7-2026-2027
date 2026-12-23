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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.challengehub.hackathon.dto.InscriptionRequest;
import tn.esprit.challengehub.hackathon.dto.InscriptionResponse;
import tn.esprit.challengehub.hackathon.service.InscriptionService;

@RestController
@RequestMapping("/api/inscriptions")
@Tag(name = "Inscriptions")
public class InscriptionController {

    private final InscriptionService service;

    public InscriptionController(InscriptionService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PARTICIPANT','ADMIN')")
    @Operation(summary = "Inscrire une équipe à un hackathon (chef d'équipe)")
    @ApiResponse(responseCode = "201", description = "Inscription créée")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "401", description = "Non authentifié")
    @ApiResponse(responseCode = "403", description = "L'appelant n'est pas le chef d'équipe")
    @ApiResponse(responseCode = "404", description = "Équipe ou hackathon introuvable")
    @ApiResponse(responseCode = "409", description = "Déjà inscrite, hackathon non ouvert, ou équipe plus grande que tailleMaxEquipe")
    public InscriptionResponse inscrire(@Valid @RequestBody InscriptionRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.inscrire(request, jwt);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MS4','MS6')")
    @Operation(summary = "Inscription d'une équipe (interne : appelé par MS4)",
            description = "Endpoint interne, appelé uniquement par MS4 à chaque soumission. "
                    + "Sans hackathonId, renvoie la dernière inscription de l'équipe.")
    @ApiResponse(responseCode = "200", description = "Inscription trouvée")
    @ApiResponse(responseCode = "404", description = "Équipe non inscrite")
    public InscriptionResponse trouver(@RequestParam Long equipeId,
                                       @RequestParam(required = false) Long hackathonId) {
        return service.trouver(equipeId, hackathonId);
    }
}
