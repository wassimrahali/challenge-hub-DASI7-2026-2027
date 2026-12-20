package tn.esprit.challengehub.talent.controller;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.document.Portfolio;
import tn.esprit.challengehub.talent.dto.ParticipationRequest;
import tn.esprit.challengehub.talent.dto.VisibiliteRequest;
import tn.esprit.challengehub.talent.service.PortfolioService;
import tn.esprit.challengehub.talent.service.SecurityAccessService;


@RestController
@Validated
@RequestMapping("/api/portfolios")
public class PortfolioController {

    private final PortfolioService portfolioService;
    private final SecurityAccessService securityAccessService;

    public PortfolioController(PortfolioService portfolioService, SecurityAccessService securityAccessService) {
        this.portfolioService = portfolioService;
        this.securityAccessService = securityAccessService;
    }

    @Operation(summary="Lire un portfolio : propriétaire, ADMIN ou recruteur si visible")
    @GetMapping("/{userId}")
    public Portfolio getPortfolio(
            @PathVariable("userId") @jakarta.validation.constraints.NotBlank String userId,
            Authentication authentication) {
        Portfolio portfolio = portfolioService.getPortfolio(userId);
        if (!securityAccessService.canViewPortfolio(authentication, portfolio)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès au portfolio refusé");
        }
        return portfolio;
    }

    @Operation(summary="Créer le portfolio du propriétaire, privé par défaut")
    @PostMapping("/{userId}")
    public Portfolio create(@PathVariable @jakarta.validation.constraints.NotBlank String userId, Authentication authentication) {
        checkOwner(authentication,userId);
        return portfolioService.create(userId);
    }

    @Operation(summary="Modifier badges et compétences du propriétaire")
    @PatchMapping("/{userId}")
    public Portfolio update(@PathVariable @jakarta.validation.constraints.NotBlank String userId,
            @Valid @RequestBody tn.esprit.challengehub.talent.dto.PortfolioUpdate request,Authentication authentication) {
        checkOwner(authentication,userId);
        return portfolioService.update(userId,request);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @jakarta.validation.constraints.NotBlank String userId,Authentication authentication) {
        checkOwner(authentication,userId);
        portfolioService.delete(userId);
    }

    private void checkOwner(Authentication authentication,String userId) {
        if(!securityAccessService.isOwnerOrAdmin(authentication,userId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Accès réservé au propriétaire");
    }

    @Operation(summary="Choisir la visibilité aux recruteurs")
    @PatchMapping("/{userId}/visibilite")
    public Portfolio updateVisibility(
            @PathVariable("userId") @jakarta.validation.constraints.NotBlank String userId,
            @Valid @RequestBody VisibiliteRequest request,
            Authentication authentication) {
        if (!securityAccessService.isOwnerOrAdmin(authentication, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Modification du portfolio refusée");
        }
        return portfolioService.setVisibility(userId, request.visible());
    }

    @Operation(summary="MS6 → MS7 : enregistrer une participation validée (rôle MS6 ou ADMIN)")
    @PostMapping("/participations")
    @ResponseStatus(HttpStatus.OK)
    public Portfolio addParticipation(
            @Valid @RequestBody ParticipationRequest request,
            Authentication authentication) {
        if (!securityAccessService.isInternalServiceOrAdmin(authentication)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Endpoint réservé aux services internes");
        }
        return portfolioService.addParticipation(request);
    }
}