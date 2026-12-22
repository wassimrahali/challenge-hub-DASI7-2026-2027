package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import feign.FeignException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ExecutionDependenciesController {
    private final ProblemesClient problemes;
    private final SoumissionsClient soumissions;
    private final ClassementClient classement;
    private final HackathonsClient hackathons;

    ExecutionDependenciesController(
            ProblemesClient problemes, SoumissionsClient soumissions, ClassementClient classement, HackathonsClient hackathons) {
        this.problemes = problemes;
        this.soumissions = soumissions;
        this.classement = classement;
        this.hackathons = hackathons;
    }

    @GetMapping("/api/hackathons/{id}")
    JsonNode hackathon(@PathVariable("id") String id) { return hackathons.lire(id); }

    @GetMapping("/api/classements/{id}")
    JsonNode ranking(@PathVariable("id") String id) { return classement.lire(id); }

    @GetMapping("/api/problemes/{id}")
    JsonNode problem(@PathVariable("id") String id) {
        return problemes.problem(id);
    }

    @GetMapping("/api/problemes/{id}/cas-tests")
    JsonNode tests(@PathVariable("id") String id) {
        return problemes.tests(id);
    }

    @GetMapping("/api/soumissions/{id}")
    JsonNode soumission(@PathVariable("id") String id) {
        return soumissions.lire(id);
    }

    @PatchMapping("/api/soumissions/{id}/statut")
    ResponseEntity<Void> statut(@PathVariable("id") String id, @RequestBody JsonNode body) {
        soumissions.modifierStatut(id, body);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/classements/scores")
    ResponseEntity<Void> score(@RequestBody JsonNode body) {
        classement.envoyerScore(body);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(FeignException.class)
    ResponseEntity<Void> handleFeignError(FeignException exception) {
        int status = exception.status();
        return ResponseEntity.status(status >= 400 && status < 600 ? status : 503).build();
    }
}
