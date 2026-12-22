package tn.esprit.challengehub.talent.controller;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.document.Candidature;
import tn.esprit.challengehub.talent.dto.CandidatResponse;
import tn.esprit.challengehub.talent.dto.CandidatureRequest;
import tn.esprit.challengehub.talent.service.PortfolioService;
import tn.esprit.challengehub.talent.service.RecrutementService;
import tn.esprit.challengehub.talent.service.SecurityAccessService;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/recrutements")
public class RecrutementController {

    private final PortfolioService portfolioService;
    private final RecrutementService recrutementService;
    private final SecurityAccessService securityAccessService;

    public RecrutementController(
            PortfolioService portfolioService,
            RecrutementService recrutementService,
            SecurityAccessService securityAccessService) {
        this.portfolioService = portfolioService;
        this.recrutementService = recrutementService;
        this.securityAccessService = securityAccessService;
    }

    @Operation(summary="MS7 → MS6 : filtrer les candidats visibles",
            description="top et problemeId déclenchent les clients Feign vers MS6. equipeId doit être présent dans les participations reçues de MS6. problemeResolu seul utilise le nombre local de problèmes résolus. Rôles ORGANISATEUR ou ADMIN.")
    @GetMapping("/candidats")
    public List<CandidatResponse> getCandidates(
            @RequestParam("hackathonId") @Positive Long hackathonId,
            @RequestParam(value = "top", required = false) @Min(1) Integer top,
            @RequestParam(value = "problemeResolu", required = false) Boolean problemeResolu,
            @RequestParam(value = "problemeId", required = false) @Positive Long problemeId,
            Authentication authentication) {
        if (!securityAccessService.isRecruiterOrAdmin(authentication)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé aux recruteurs");
        }
        return portfolioService.findCandidates(hackathonId, top, problemeResolu, problemeId);
    }

    @GetMapping
    public List<Candidature> list(@RequestParam @jakarta.validation.constraints.NotBlank String entrepriseId, Authentication authentication) {
        if(!securityAccessService.canRecruitForEnterprise(authentication,entrepriseId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Accès refusé");
        return recrutementService.list(entrepriseId);
    }

    @GetMapping("/{id}")
    public Candidature get(@org.springframework.web.bind.annotation.PathVariable String id, Authentication authentication) {
        var candidature=recrutementService.get(id);
        if(!securityAccessService.canRecruitForEnterprise(authentication,candidature.getEntrepriseId())
                && !securityAccessService.isOwnerOrAdmin(authentication,candidature.getUserId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Accès refusé");
        return candidature;
    }

    @Operation(summary="MS7 → MS1 → SMTP : présélectionner et programmer le contact",
            description="Le candidat doit avoir un portfolio visible et une participation au hackathon. La candidature est conservée dans MongoDB avant l’envoi. Le planificateur lit MS1 via Feign puis envoie l’email. CONTACTE et dateContact indiquent l’envoi réussi. En cas de panne, la candidature reste PRESELECTIONNE et l’envoi est retenté.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Candidature preselect(
            @Valid @RequestBody CandidatureRequest request,
            Authentication authentication) {
        if (!securityAccessService.canRecruitForEnterprise(authentication, request.entrepriseId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé aux recruteurs");
        }
        return recrutementService.preselect(request);
    }
}