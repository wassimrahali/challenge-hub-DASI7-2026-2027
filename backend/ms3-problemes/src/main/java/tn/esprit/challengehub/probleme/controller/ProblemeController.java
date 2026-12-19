
package tn.esprit.challengehub.probleme.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

import tn.esprit.challengehub.probleme.dto.ProblemeRequest;
import tn.esprit.challengehub.probleme.entity.Probleme;
import tn.esprit.challengehub.probleme.service.ProblemeService;

import java.util.List;

@RestController
@RequestMapping("/api/problemes")
@RequiredArgsConstructor
public class ProblemeController {

    private final ProblemeService service;

    @GetMapping
    public List<Probleme> getAll() {
        return service.getAll();
    }

    @Operation(summary = "MS4 / MS6 → MS3 : lire un problème",
            description = "MS4 consulte les langages acceptés et le hackathon. MS6 consulte les points pour convertir un pourcentage en points. Lecture publique sans cas cachés.")
    @GetMapping("/{id}")
    public Probleme getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @SecurityRequirement(name = "keycloak")
    @Operation(summary = "MS3 → MS2 : créer un problème",
            description = "Appelle MS2 par OpenFeign et Eureka pour vérifier le hackathon. "
            + "ADMIN ou ORGANISATEUR propriétaire requis. Enregistre ensuite un événement PostgreSQL, "
            + "publié sur RabbitMQ par le planificateur. HTTP 404 si le hackathon est absent, 503 si MS2 est indisponible.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Probleme add(
            @Valid @RequestBody ProblemeRequest request) {
        return service.add(request);
    }

    @SecurityRequirement(name = "keycloak")
    @Operation(summary = "MS3 → MS2 : modifier un problème",
            description = "Vérifie les droits sur le hackathon auprès de MS2, modifie le problème et programme problem.updated sur RabbitMQ.")
    @PutMapping("/{id}")
    public Probleme update(
            @PathVariable Long id,
            @Valid @RequestBody ProblemeRequest request) {
        return service.update(id, request);
    }

    @SecurityRequirement(name = "keycloak")
    @Operation(summary = "MS3 → MS2 : supprimer un problème",
            description = "Vérifie le propriétaire auprès de MS2, supprime les cas de test et programme problem.deleted sur RabbitMQ.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/hackathon/{id}")
    public List<Probleme> getByHackathon(
            @PathVariable Long id) {
        return service.getByHackathon(id);
    }
}
