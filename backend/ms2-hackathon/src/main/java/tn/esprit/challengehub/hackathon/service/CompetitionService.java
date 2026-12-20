package tn.esprit.challengehub.hackathon.service;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.hackathon.entity.*;
import tn.esprit.challengehub.hackathon.repository.*;

@Service
public class CompetitionService {
    private final HackathonRepository hackathons;
    private final EquipeRepository equipes;
    private final MembreRepository membres;
    private final InscriptionRepository inscriptions;
    private final OrganisateurAccess access;
    private final RestTemplate users;
    public CompetitionService(HackathonRepository hackathons,EquipeRepository equipes,MembreRepository membres,
                              InscriptionRepository inscriptions,OrganisateurAccess access,RestTemplate users) {
        this.hackathons=hackathons;this.equipes=equipes;this.membres=membres;
        this.inscriptions=inscriptions;this.access=access;this.users=users;
    }
    private ResponseStatusException missing(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND,message); }
    private Hackathon lock(Long id) {
        return hackathons.lockById(id).orElseThrow(()->missing("Hackathon introuvable"));
    }
    private Equipe team(Long id) { return equipes.findById(id).orElseThrow(()->missing("Équipe introuvable")); }
    private void mutable(Hackathon h) {
        if(h.getStatut()==StatutHackathon.EN_COURS || h.getStatut()==StatutHackathon.CLOTURE)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Les équipes et membres sont figés après le démarrage");
    }
    public Equipe readTeam(Long id) { return team(id); }
    public List<Equipe> teams(Long hackathonId) {
        hackathons.findById(hackathonId).orElseThrow(()->missing("Hackathon introuvable"));
        return equipes.findByHackathonId(hackathonId);
    }
    public List<Membre> members(Long equipeId) { team(equipeId);return membres.findByEquipeIdOrderByIdAsc(equipeId); }
    public List<Inscription> registrations(Long equipeId,Long hackathonId) {
        if(equipeId!=null) return inscriptions.findByEquipeId(equipeId);
        if(hackathonId!=null) return inscriptions.findByHackathonId(hackathonId);
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"equipeId ou hackathonId requis");
    }
    @Transactional public Equipe createTeam(Long hackathonId,String nom) {
        var h=lock(hackathonId);access.verify(h.getOrganisateurId());mutable(h);
        var team=new Equipe();team.setHackathonId(hackathonId);team.setNom(nom);return equipes.save(team);
    }
    @Transactional public Membre addMember(Long equipeId,String utilisateurId,Long legacyUserId) {
        var team=team(equipeId);var h=lock(team.getHackathonId());access.verify(h.getOrganisateurId());mutable(h);
        if(membres.existsByEquipeIdAndUtilisateurId(equipeId,utilisateurId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Membre déjà présent");
        for(var member:membres.findByUtilisateurId(utilisateurId)) {
            if(team(member.getEquipeId()).getHackathonId().equals(h.getId()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Utilisateur déjà membre d’une équipe de ce hackathon");
        }
        if(h.getTailleMaxEquipe()!=null && membres.countByEquipeId(equipeId)>=h.getTailleMaxEquipe())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Équipe complète");
        try {
            Map<?,?> user=users.getForObject("http://user-service/api/utilisateurs/{id}",Map.class,utilisateurId);
            if(user==null || !utilisateurId.equals(String.valueOf(user.get("id"))) || !"PARTICIPANT".equals(user.get("role")))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Le membre doit être un participant MS1 existant");
        } catch(HttpClientErrorException.NotFound ex) { throw missing("Participant introuvable dans MS1"); }
        catch(RestClientException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"MS1 indisponible",ex); }
        var member=new Membre();member.setEquipeId(equipeId);member.setUtilisateurId(utilisateurId);member.setUserId(legacyUserId);
        return membres.save(member);
    }
    @Transactional public Inscription register(Long hackathonId,Long equipeId) {
        var h=lock(hackathonId);access.verify(h.getOrganisateurId());
        if(h.getStatut()!=StatutHackathon.INSCRIPTIONS_OUVERTES)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Les inscriptions doivent être ouvertes");
        var team=team(equipeId);
        if(!hackathonId.equals(team.getHackathonId())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Équipe hors du hackathon");
        if(membres.countByEquipeId(equipeId)==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Équipe sans membres");
        if(inscriptions.existsByHackathonIdAndEquipeId(hackathonId,equipeId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Équipe déjà inscrite");
        var row=new Inscription();row.setEquipeId(equipeId);row.setHackathonId(hackathonId);return inscriptions.save(row);
    }
    @Transactional public Hackathon changeStatus(Long id,StatutHackathon next) {
        var h=lock(id);access.verify(h.getOrganisateurId());
        if(next==h.getStatut()) return h;
        if(next.ordinal()!=h.getStatut().ordinal()+1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Transitions : BROUILLON → INSCRIPTIONS_OUVERTES → EN_COURS → CLOTURE");
        if(next==StatutHackathon.EN_COURS && inscriptions.findByHackathonId(id).isEmpty())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Aucune équipe inscrite");
        h.setStatut(next);return hackathons.save(h);
    }
    @Transactional public void removeTeam(Long id) {
        var team=team(id);var h=lock(team.getHackathonId());access.verify(h.getOrganisateurId());mutable(h);
        membres.deleteByEquipeId(id);inscriptions.deleteByEquipeId(id);equipes.delete(team);
    }
    @Transactional public void removeForHackathon(Long id) {
        for(var team:equipes.findByHackathonId(id)) {
            membres.deleteByEquipeId(team.getId());inscriptions.deleteByEquipeId(team.getId());equipes.delete(team);
        }
    }
}
