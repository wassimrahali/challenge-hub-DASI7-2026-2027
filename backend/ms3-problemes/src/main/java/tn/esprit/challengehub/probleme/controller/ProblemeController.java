
package tn.esprit.challengehub.probleme.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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

    @GetMapping("/{id}")
    public Probleme getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @SecurityRequirement(name = "keycloak")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Probleme add(
            @Valid @RequestBody ProblemeRequest request) {
        return service.add(request);
    }

    @SecurityRequirement(name = "keycloak")
    @PutMapping("/{id}")
    public Probleme update(
            @PathVariable Long id,
            @Valid @RequestBody ProblemeRequest request) {
        return service.update(id, request);
    }

    @SecurityRequirement(name = "keycloak")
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
