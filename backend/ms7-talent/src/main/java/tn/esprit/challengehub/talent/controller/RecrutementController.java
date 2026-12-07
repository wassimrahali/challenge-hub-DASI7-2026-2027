package tn.esprit.challengehub.talent.controller;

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

    @GetMapping("/candidats")
    public List<CandidatResponse> getCandidates(
            @RequestParam("hackathonId") @Positive Long hackathonId,
            @RequestParam(value = "top", required = false) @Min(1) Integer top,
            @RequestParam(value = "problemeResolu", required = false) Boolean problemeResolu,
            Authentication authentication) {
        if (!securityAccessService.isRecruiterOrAdmin(authentication)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé aux recruteurs");
        }
        return portfolioService.findCandidates(hackathonId, top, problemeResolu);
    }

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