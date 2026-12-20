package tn.esprit.challengehub.hackathon;

import org.junit.jupiter.api.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.hackathon.entity.*;
import tn.esprit.challengehub.hackathon.repository.*;
import tn.esprit.challengehub.hackathon.service.*;

class HackathonApplicationTests {
    private final HackathonRepository hackathons=mock(HackathonRepository.class);
    private final EquipeRepository equipes=mock(EquipeRepository.class);
    private final MembreRepository membres=mock(MembreRepository.class);
    private final InscriptionRepository inscriptions=mock(InscriptionRepository.class);
    private final RestTemplate users=mock(RestTemplate.class);
    private final OrganisateurAccess access=new OrganisateurAccess();
    private final CompetitionService service=new CompetitionService(hackathons,equipes,membres,inscriptions,access,users);
    private Hackathon h;
    @BeforeEach void prepare() {
        var jwt=Jwt.withTokenValue("test").header("alg","RS256").subject("organizer").claim("userId",1L).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_ORGANISATEUR"))));
        h=new Hackathon();h.setId(5L);h.setOrganisateurId(1L);h.setTailleMaxEquipe(2);
        when(hackathons.lockById(5L)).thenReturn(Optional.of(h));
        var team=new Equipe();team.setId(9L);team.setHackathonId(5L);team.setNom("Team");
        when(equipes.findById(9L)).thenReturn(Optional.of(team));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void rejectsOtherOrganizer() {
        assertThatThrownBy(()->access.verify(2L)).isInstanceOf(ResponseStatusException.class);
    }
    @Test void freezesMembersAfterStart() {
        h.setStatut(StatutHackathon.EN_COURS);
        assertThatThrownBy(()->service.addMember(9L,"uuid",null)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(users);
    }
    @Test void enforcesTeamSizeBeforeMS1Lookup() {
        when(membres.countByEquipeId(9L)).thenReturn(2L);
        assertThatThrownBy(()->service.addMember(9L,"uuid",null)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(users);
    }
    @Test void verifiesMS1ParticipantAndKeepsUuid() {
        String uuid="8f8aaf1f-2be5-4840-80d4-a42e14152755";
        when(users.getForObject("http://user-service/api/utilisateurs/{id}",Map.class,uuid))
            .thenReturn(Map.of("id",uuid,"role","PARTICIPANT"));
        when(membres.save(any())).thenAnswer(call->call.getArgument(0));
        var result=service.addMember(9L,uuid,2L);
        assertThat(result.getUtilisateurId()).isEqualTo(uuid);
        assertThat(result.getUserId()).isEqualTo(2L);
    }
    @Test void registrationRequiresMembersAndOpenPeriod() {
        assertThatThrownBy(()->service.register(5L,9L)).isInstanceOf(ResponseStatusException.class);
        h.setStatut(StatutHackathon.INSCRIPTIONS_OUVERTES);
        assertThatThrownBy(()->service.register(5L,9L)).isInstanceOf(ResponseStatusException.class);
        when(membres.countByEquipeId(9L)).thenReturn(1L);
        when(inscriptions.save(any())).thenAnswer(call->call.getArgument(0));
        assertThat(service.register(5L,9L).getHackathonId()).isEqualTo(5L);
    }
    @Test void preventsSkippingCompetitionStages() {
        assertThatThrownBy(()->service.changeStatus(5L,StatutHackathon.CLOTURE)).isInstanceOf(ResponseStatusException.class);
        when(hackathons.save(any())).thenAnswer(call->call.getArgument(0));
        assertThat(service.changeStatus(5L,StatutHackathon.INSCRIPTIONS_OUVERTES).getStatut()).isEqualTo(StatutHackathon.INSCRIPTIONS_OUVERTES);
    }
}
