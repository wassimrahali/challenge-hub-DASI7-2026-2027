
package tn.esprit.challengehub.probleme.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import tn.esprit.challengehub.probleme.dto.CasDeTestRequest;
import tn.esprit.challengehub.probleme.dto.CasDeTestResponse;
import tn.esprit.challengehub.probleme.service.CasDeTestService;

import java.util.List;

@RestController
@RequestMapping("/api/problemes")
@RequiredArgsConstructor
public class CasDeTestController {

    private final CasDeTestService service;

    @SecurityRequirement(name = "keycloak")
    @SecurityRequirement(name = "keycloak-login",scopes={"openid"})
    @Operation(summary = "Base PostgreSQL : lister tous les inputs/tests du problème (accès protégé)", tags = {"Consultation des données"},
            description = "Retourne les entrées, sorties attendues, poids et limites, y compris les tests cachés. "
            + "Jeton Keycloak de rôle MS5, ADMIN ou ORGANISATEUR propriétaire requis. "
            + "La route MS5 POST /api/executions/evaluate/{probleme_id}/score consomme ces tests et envoie le score à MS6.")
    @GetMapping({"/{problemeId}/cas-tests", "/{problemeId}/tests"})
    public List<CasDeTestResponse> getByProbleme(
            @PathVariable Long problemeId) {
        return service.getByProbleme(problemeId);
    }

    @Operation(summary = "Base PostgreSQL : afficher les inputs et sorties des tests visibles", tags = {"Consultation des données"},
            description = "Lecture publique des cas de test visibles persistés pour ce problème : id, entree, sortieAttendue, poids et limites. Les cas cachés sont exclus. Pour les lire, utiliser /cas-tests avec les droits MS5, ADMIN ou organisateur propriétaire.")
    @GetMapping("/{problemeId}/exemples")
    public List<CasDeTestResponse> getExemples(@PathVariable Long problemeId) {
        return service.getExemples(problemeId);
    }

    @SecurityRequirement(name = "keycloak")
    @SecurityRequirement(name = "keycloak-login",scopes={"openid"})
    @GetMapping("/cas-tests/{id}")
    public CasDeTestResponse getById(@PathVariable Long id) {
        return service.read(id);
    }

    @SecurityRequirement(name = "keycloak")
    @SecurityRequirement(name = "keycloak-login",scopes={"openid"})
    @PostMapping({"/{problemeId}/cas-tests", "/{problemeId}/tests"})
    @ResponseStatus(HttpStatus.CREATED)
    public CasDeTestResponse add(
            @PathVariable Long problemeId,
            @Valid @RequestBody CasDeTestRequest request) {
        return service.add(problemeId, request);
    }

    @SecurityRequirement(name = "keycloak")
    @SecurityRequirement(name = "keycloak-login",scopes={"openid"})
    @PutMapping("/cas-tests/{id}")
    public CasDeTestResponse update(
            @PathVariable Long id,
            @Valid @RequestBody CasDeTestRequest request) {
        return service.update(id, request);
    }

    @SecurityRequirement(name = "keycloak")
    @SecurityRequirement(name = "keycloak-login",scopes={"openid"})
    @DeleteMapping("/cas-tests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
