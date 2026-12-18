package tn.esprit.challengehub.soumission.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.challengehub.soumission.document.Soumission;
import tn.esprit.challengehub.soumission.dto.AcceptedSoumissionResponse;
import tn.esprit.challengehub.soumission.dto.MeilleureSolutionResponse;
import tn.esprit.challengehub.soumission.dto.SoumissionRequest;
import tn.esprit.challengehub.soumission.dto.SoumissionResponse;
import tn.esprit.challengehub.soumission.dto.StatutUpdateRequest;
import tn.esprit.challengehub.soumission.service.SoumissionService;

import java.util.List;

@RestController
@RequestMapping("/api/soumissions")
public class SoumissionController {

    private final SoumissionService soumissionService;

    public SoumissionController(SoumissionService soumissionService) {
        this.soumissionService = soumissionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AcceptedSoumissionResponse create(@Valid @RequestBody SoumissionRequest request,
                                             Authentication authentication) {
        Soumission saved = soumissionService.create(request, authentication);
        return new AcceptedSoumissionResponse(saved.getId());
    }

    @GetMapping("/{id}")
    public SoumissionResponse getById(
            @PathVariable String id,
            Authentication authentication,
            @RequestHeader(name = "X-MS5-Internal-Token", required = false) String ms5InternalToken,
            @RequestHeader(name = "X-Internal-Token", required = false) String legacyInternalToken) {
        String internalToken = ms5InternalToken != null ? ms5InternalToken : legacyInternalToken;
        return soumissionService.getById(id, authentication, internalToken);
    }

    @GetMapping("/meilleures")
    public List<MeilleureSolutionResponse> getBestSolutions(
            @RequestParam Long problemeId, Authentication authentication) {
        return soumissionService.getBestSolutions(problemeId, authentication);
    }

    @PatchMapping("/{id}/statut")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateStatus(@PathVariable String id,
                             @Valid @RequestBody StatutUpdateRequest request,
                             Authentication authentication,
                             @RequestHeader(name = "X-MS5-Internal-Token", required = false) String ms5InternalToken,
                             @RequestHeader(name = "X-Internal-Token", required = false) String legacyInternalToken) {
        String internalToken = ms5InternalToken != null ? ms5InternalToken : legacyInternalToken;
        soumissionService.updateStatus(id, request.statut(), internalToken, authentication);
    }
}