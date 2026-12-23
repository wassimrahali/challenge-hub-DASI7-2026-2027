package tn.esprit.challengehub.hackathon.service;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.challengehub.hackathon.client.UtilisateurClient;
import tn.esprit.challengehub.hackathon.dto.EquipeRequest;
import tn.esprit.challengehub.hackathon.dto.EquipeResponse;
import tn.esprit.challengehub.hackathon.dto.InvitationRequest;
import tn.esprit.challengehub.hackathon.dto.InvitationResponse;
import tn.esprit.challengehub.hackathon.dto.EquipeResponse.MembreResponse;
import tn.esprit.challengehub.hackathon.dto.UtilisateurDto;
import tn.esprit.challengehub.hackathon.entity.Equipe;
import tn.esprit.challengehub.hackathon.entity.Invitation;
import tn.esprit.challengehub.hackathon.entity.Membre;
import tn.esprit.challengehub.hackathon.entity.StatutInvitation;
import tn.esprit.challengehub.hackathon.exception.ConflictException;
import tn.esprit.challengehub.hackathon.exception.ForbiddenException;
import tn.esprit.challengehub.hackathon.exception.NotFoundException;
import tn.esprit.challengehub.hackathon.exception.UtilisateurIntrouvableException;
import tn.esprit.challengehub.hackathon.repository.EquipeRepository;
import tn.esprit.challengehub.hackathon.repository.InvitationRepository;
import tn.esprit.challengehub.hackathon.repository.MembreRepository;
import tn.esprit.challengehub.hackathon.security.JwtUtils;

@Service
public class EquipeService {

    private final EquipeRepository equipeRepository;
    private final MembreRepository membreRepository;
    private final InvitationRepository invitationRepository;
    private final UtilisateurClient utilisateurClient;

    public EquipeService(EquipeRepository equipeRepository,
                         MembreRepository membreRepository,
                         InvitationRepository invitationRepository,
                         UtilisateurClient utilisateurClient) {
        this.equipeRepository = equipeRepository;
        this.membreRepository = membreRepository;
        this.invitationRepository = invitationRepository;
        this.utilisateurClient = utilisateurClient;
    }

    /** The caller becomes the team leader and first member. */
    @Transactional
    public EquipeResponse creer(EquipeRequest request, Jwt jwt) {
        String utilisateurId = JwtUtils.ms1UserId(jwt);
        if (utilisateurId == null || utilisateurId.isBlank()) {
            throw new ForbiddenException("Le claim ms1_user_id est requis pour créer une équipe");
        }
        Equipe equipe = new Equipe();
        equipe.setNom(request.nom());
        equipe.setChefSub(jwt.getSubject());
        equipe.setChefEmail(JwtUtils.email(jwt));

        Membre chef = new Membre();
        chef.setEquipe(equipe);
        chef.setUtilisateurId(utilisateurId);
        chef.setSub(jwt.getSubject());
        chef.setEmail(JwtUtils.email(jwt));
        equipe.getMembres().add(chef);

        return EquipeResponse.from(equipeRepository.save(equipe));
    }

    @Transactional(readOnly = true)
    public EquipeResponse findById(Long id) {
        return EquipeResponse.from(load(id));
    }

    @Transactional(readOnly = true)
    public java.util.List<MembreResponse> findMembers(Long id) {
        Equipe equipe = load(id);
        return equipe.getMembres().stream()
                .map(m -> new MembreResponse(m.getUtilisateurId(), m.getEmail(), m.getSub(),
                        m.getSub() != null && m.getSub().equals(equipe.getChefSub()) ? "CHEF" : "MEMBRE"))
                .toList();
    }

    /** No @Transactional: contains a remote call to MS1. */
    public InvitationResponse inviter(Long equipeId, InvitationRequest request, Jwt jwt) {
        Equipe equipe = load(equipeId);
        if (!jwt.getSubject().equals(equipe.getChefSub())) {
            throw new ForbiddenException("Seul le chef d'équipe peut inviter");
        }

        UtilisateurDto user;
        try {
            user = utilisateurClient.getById(request.utilisateurId(), JwtUtils.bearer(jwt));   // 404 / 503
        } catch (UtilisateurIntrouvableException e) {
            throw new NotFoundException("Utilisateur introuvable : " + request.utilisateurId());
        }

        boolean dejaMembre = membreRepository.existsByEquipeIdAndUtilisateurId(equipeId, request.utilisateurId())
                || (user.email() != null && membreRepository.existsByEquipeIdAndEmailIgnoreCase(equipeId, user.email()));
        if (dejaMembre) {
            throw new ConflictException("Cet utilisateur est déjà membre de l'équipe");
        }
        if (invitationRepository.existsByEquipeIdAndUtilisateurIdAndStatut(
                equipeId, request.utilisateurId(), StatutInvitation.EN_ATTENTE)) {
            throw new ConflictException("Cet utilisateur a déjà une invitation en attente");
        }

        Invitation invitation = new Invitation();
        invitation.setEquipeId(equipeId);
        invitation.setUtilisateurId(request.utilisateurId());
        invitation.setEmail(user.email());
        return InvitationResponse.from(invitationRepository.save(invitation));
    }

    /** The invited user accepts; his JWT email must match the invitation email. */
    @Transactional
    public EquipeResponse accepter(Long equipeId, Long invitationId, Jwt jwt) {
        Invitation invitation = invitationRepository.findById(invitationId)
                .filter(i -> i.getEquipeId().equals(equipeId))
                .orElseThrow(() -> new NotFoundException("Invitation introuvable : " + invitationId));

        String email = JwtUtils.email(jwt);
        if (email == null || invitation.getEmail() == null || !email.equalsIgnoreCase(invitation.getEmail())) {
            throw new ForbiddenException("Cette invitation ne vous est pas destinée");
        }
        if (invitation.getStatut() != StatutInvitation.EN_ATTENTE) {
            throw new ConflictException("Invitation déjà traitée : " + invitation.getStatut());
        }

        Equipe equipe = load(equipeId);
        Membre membre = new Membre();
        membre.setEquipe(equipe);
        membre.setUtilisateurId(invitation.getUtilisateurId());
        membre.setSub(jwt.getSubject());
        membre.setEmail(email);
        equipe.getMembres().add(membre);
        invitation.setStatut(StatutInvitation.ACCEPTEE);

        return EquipeResponse.from(equipeRepository.save(equipe));
    }

    private Equipe load(Long id) {
        return equipeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Équipe introuvable : " + id));
    }
}
