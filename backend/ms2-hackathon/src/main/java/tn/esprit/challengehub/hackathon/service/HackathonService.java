package tn.esprit.challengehub.hackathon.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.challengehub.hackathon.client.UtilisateurClient;
import tn.esprit.challengehub.hackathon.dto.HackathonRequest;
import tn.esprit.challengehub.hackathon.dto.HackathonResponse;
import tn.esprit.challengehub.hackathon.dto.UtilisateurDto;
import tn.esprit.challengehub.hackathon.entity.Hackathon;
import tn.esprit.challengehub.hackathon.entity.StatutHackathon;
import tn.esprit.challengehub.hackathon.exception.ConflictException;
import tn.esprit.challengehub.hackathon.exception.ForbiddenException;
import tn.esprit.challengehub.hackathon.exception.NotFoundException;
import tn.esprit.challengehub.hackathon.exception.UtilisateurIntrouvableException;
import tn.esprit.challengehub.hackathon.repository.HackathonRepository;
import tn.esprit.challengehub.hackathon.security.JwtUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class HackathonService {

    private final HackathonRepository repository;
    private final UtilisateurClient utilisateurClient;
    private final boolean matchEmail;

    public HackathonService(HackathonRepository repository,
                            UtilisateurClient utilisateurClient,
                            @Value("${ms2.organizer-check.match-email:true}") boolean matchEmail) {
        this.repository = repository;
        this.utilisateurClient = utilisateurClient;
        this.matchEmail = matchEmail;
    }

    /** No @Transactional here: the MS1 call must not hold a DB connection. */
    public HackathonResponse create(HackathonRequest request, Jwt jwt) {
        validerDate(request.dateDebut());
        verifierOrganisateur(request.organisateurId(), jwt);   // 403 / 503, never skipped

        Hackathon hackathon = new Hackathon();
        applyRequest(hackathon, request);
        hackathon.setOrganisateurId(request.organisateurId());
        hackathon.setOrganisateurSub(jwt.getSubject());
        hackathon.setStatut(StatutHackathon.BROUILLON);
        return HackathonResponse.from(repository.save(hackathon));
    }

    @Transactional(readOnly = true)
    public List<HackathonResponse> findAll() {
        return repository.findAll().stream().map(HackathonResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public HackathonResponse findById(Long id) {
        return HackathonResponse.from(load(id));
    }

    @Transactional
    public HackathonResponse update(Long id, HackathonRequest request, Jwt jwt) {
        validerDate(request.dateDebut());
        Hackathon hackathon = load(id);
        verifierProprietaire(hackathon, jwt);
        applyRequest(hackathon, request);   // organisateurId / owner are never changed here
        return HackathonResponse.from(repository.save(hackathon));
    }

    @Transactional
    public HackathonResponse changerStatut(Long id, StatutHackathon cible, Jwt jwt) {
        Hackathon hackathon = load(id);
        verifierProprietaire(hackathon, jwt);
        if (!hackathon.getStatut().peutPasserA(cible)) {
            throw new ConflictException("Transition interdite : " + hackathon.getStatut() + " -> " + cible);
        }
        hackathon.setStatut(cible);
        return HackathonResponse.from(repository.save(hackathon));
    }

    @Transactional
    public void delete(Long id, Jwt jwt) {
        Hackathon hackathon = load(id);
        verifierProprietaire(hackathon, jwt);
        repository.delete(hackathon);
    }

    // ---------------------------------------------------------------- helpers

    private Hackathon load(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Hackathon introuvable : " + id));
    }

    /** Owner of the hackathon, or ADMIN. Legacy rows without owner are editable by ADMIN only. */
    private void verifierProprietaire(Hackathon hackathon, Jwt jwt) {
        if (JwtUtils.hasRole(jwt, "ADMIN")) {
            return;
        }
        if (hackathon.getOrganisateurSub() == null || !hackathon.getOrganisateurSub().equals(jwt.getSubject())) {
            throw new ForbiddenException("Seul l'organisateur propriétaire peut modifier ce hackathon");
        }
    }

    /** The organizer must exist in MS1, be validated, and be the connected user. MS1 down => 503. */
    private void verifierOrganisateur(String organisateurId, Jwt jwt) {
        String tokenUserId = JwtUtils.ms1UserId(jwt);
        if (tokenUserId == null || !tokenUserId.equals(organisateurId)) {
            throw new ForbiddenException("L'organisateur doit correspondre au claim ms1_user_id");
        }
        UtilisateurDto user;
        try {
            user = utilisateurClient.getById(organisateurId, JwtUtils.bearer(jwt));
        } catch (UtilisateurIntrouvableException e) {
            throw new ForbiddenException("Organisateur inconnu : " + organisateurId);
        }
        if (Boolean.FALSE.equals(user.estValideResolu())) {
            throw new ForbiddenException("L'organisateur n'est pas validé");
        }
        if (matchEmail) {
            String claim = JwtUtils.email(jwt);
            if (claim == null || user.email() == null || !claim.equalsIgnoreCase(user.email())) {
                throw new ForbiddenException("L'organisateur ne correspond pas à l'utilisateur connecté");
            }
        }
    }

    private void validerDate(String dateDebut) {
        try {
            LocalDateTime.parse(dateDebut);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("dateDebut invalide (format ISO attendu : 2026-12-25T10:00:00)");
        }
    }

    private void applyRequest(Hackathon hackathon, HackathonRequest request) {
        hackathon.setTitre(request.titre());
        hackathon.setDescription(request.description());
        hackathon.setDateDebut(request.dateDebut());
        hackathon.setDureeHeures(request.dureeHeures());
        hackathon.setTailleMaxEquipe(request.tailleMaxEquipe());
        hackathon.setPrix(request.prix());
    }
}
