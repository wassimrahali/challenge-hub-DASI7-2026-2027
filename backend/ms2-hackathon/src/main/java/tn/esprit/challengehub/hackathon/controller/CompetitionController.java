package tn.esprit.challengehub.hackathon.controller;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import tn.esprit.challengehub.hackathon.entity.*;
import tn.esprit.challengehub.hackathon.service.CompetitionService;

@RestController @Validated
@Tag(name="Équipes et communications",description="Contrats MS2 utilisés par MS4 et MS6. Écritures réservées à l’organisateur propriétaire ou ADMIN.")
public class CompetitionController {
    private final CompetitionService service;
    public CompetitionController(CompetitionService service) { this.service=service; }
    public record TeamRequest(@NotNull @Positive Long hackathonId,@NotBlank @Size(max=120) String nom) {}
    public record MemberRequest(@NotBlank @Pattern(regexp="[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") String utilisateurId,@Positive Long userId) {}
    public record RegistrationRequest(@NotNull @Positive Long hackathonId,@NotNull @Positive Long equipeId) {}
    public record StatusRequest(@NotNull StatutHackathon statut) {}

    @GetMapping("/api/equipes")
    @Operation(summary="Lister les équipes persistées d’un hackathon")
    public List<Equipe> teams(@RequestParam @Positive Long hackathonId) { return service.teams(hackathonId); }
    @GetMapping("/api/equipes/{id}")
    public Equipe team(@PathVariable @Positive Long id) { return service.readTeam(id); }
    @GetMapping("/api/equipes/{id}/membres")
    @Operation(summary="MS4 / MS6 → MS2 : lire les membres réels de l’équipe",description="utilisateurId est l’UUID MS1 utilisé par MS6/MS7 ; userId numérique est un identifiant de compatibilité facultatif pour MS4. Aucun email ni profil personnel retourné.")
    public List<Membre> members(@PathVariable @Positive Long id) { return service.members(id); }
    @GetMapping("/api/inscriptions")
    @Operation(summary="MS4 → MS2 : vérifier l’inscription d’une équipe")
    public List<Inscription> registrations(@RequestParam(required=false) @Positive Long equipeId,
                                         @RequestParam(required=false) @Positive Long hackathonId) {
        return service.registrations(equipeId,hackathonId);
    }
    @PostMapping("/api/equipes") @ResponseStatus(HttpStatus.CREATED) @SecurityRequirement(name="keycloak-login")
    public Equipe create(@Valid @RequestBody TeamRequest body) { return service.createTeam(body.hackathonId(),body.nom()); }
    @PostMapping("/api/equipes/{id}/membres") @ResponseStatus(HttpStatus.CREATED) @SecurityRequirement(name="keycloak-login")
    @Operation(summary="MS2 → MS1 : ajouter un participant existant",description="Vérifie MS1 via Eureka et respecte taille maximale, unicité et gel des membres après démarrage.")
    public Membre add(@PathVariable @Positive Long id,@Valid @RequestBody MemberRequest body) { return service.addMember(id,body.utilisateurId(),body.userId()); }
    @PostMapping("/api/inscriptions") @ResponseStatus(HttpStatus.CREATED) @SecurityRequirement(name="keycloak-login")
    public Inscription register(@Valid @RequestBody RegistrationRequest body) { return service.register(body.hackathonId(),body.equipeId()); }
    @PatchMapping("/api/hackathons/{id}/statut") @SecurityRequirement(name="keycloak-login")
    public Hackathon status(@PathVariable @Positive Long id,@Valid @RequestBody StatusRequest body) { return service.changeStatus(id,body.statut()); }
    @DeleteMapping("/api/equipes/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @SecurityRequirement(name="keycloak-login")
    public void remove(@PathVariable @Positive Long id) { service.removeTeam(id); }
}
