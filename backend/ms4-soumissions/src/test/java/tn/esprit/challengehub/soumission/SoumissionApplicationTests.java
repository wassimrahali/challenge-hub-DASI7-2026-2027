package tn.esprit.challengehub.soumission;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.soumission.client.*;
import tn.esprit.challengehub.soumission.document.*;
import tn.esprit.challengehub.soumission.dto.*;
import tn.esprit.challengehub.soumission.repository.SoumissionRepository;
import tn.esprit.challengehub.soumission.service.*;

class SoumissionApplicationTests {
    private final SoumissionRepository repository = mock(SoumissionRepository.class);
    private final RemoteServiceGateway remote = mock(RemoteServiceGateway.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private SoumissionService service;
    private final SoumissionRequest request = new SoumissionRequest(1L,2L,3L,Langage.PYTHON,"print(1)");
    private Soumission stored;

    private Authentication identity(String role) {
        var jwt = Jwt.withTokenValue("test").header("alg","RS256").subject("participant-sub")
                .claim("userId",12L).build();
        return new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_"+role)));
    }

    @BeforeEach
    void setup() {
        service = new SoumissionService(repository,remote,rabbit,new SecurityAccessService(),
                "rabbitmq","challengehub.submissions","submission.created","internal-secret",true);
        when(remote.getHackathon(1L)).thenReturn(new HackathonClient.HackathonInfo(
                1L,"9","organizer-sub","EN_COURS","Test Hackathon"));
        when(remote.getInscriptions(3L,1L)).thenReturn(new HackathonClient.RegistrationInfo(1L,3L,1L,null));
        when(remote.getTeam(3L)).thenReturn(new HackathonClient.TeamInfo(3L,"Team","participant-sub"));
        when(remote.getTeamMembers(3L)).thenReturn(List.of(
                new HackathonClient.MemberInfo("12","participant@example.test","participant-sub","CHEF")));
        when(remote.getProbleme(2L)).thenReturn(new ProblemeClient.ProblemeInfo(2L,1L,List.of(Langage.PYTHON)));
        when(repository.save(any())).thenAnswer(call -> { Soumission value=call.getArgument(0); value.setId("s1");return value; });
        stored=new Soumission("s1",1L,2L,3L,12L,Langage.PYTHON,"print(1)",LocalDateTime.now(),StatutSoumission.EN_ATTENTE);
        when(repository.findById("s1")).thenReturn(Optional.of(stored));
    }

    @Test void createsAndPublishesOnlyForRegisteredMember() {
        var result=service.create(request,identity("PARTICIPANT"));
        assertThat(result.getParticipantKeycloakId()).isEqualTo("participant-sub");
        verify(rabbit).convertAndSend(eq("challengehub.submissions"),eq("submission.created"),
                any(ExecutionTrigger.class),any(MessagePostProcessor.class));
    }
    @Test void rejectsRegistrationForAnotherHackathon() {
        when(remote.getInscriptions(3L,1L)).thenReturn(new HackathonClient.RegistrationInfo(1L,3L,99L,null));
        assertThatThrownBy(()->service.create(request,identity("PARTICIPANT"))).isInstanceOf(ResponseStatusException.class);
        verify(repository,never()).save(any());
    }
    @Test void rejectsAnotherTeam() {
        when(remote.getInscriptions(3L,1L)).thenReturn(new HackathonClient.RegistrationInfo(1L,99L,1L,null));
        assertThatThrownBy(()->service.create(request,identity("PARTICIPANT"))).isInstanceOf(ResponseStatusException.class);
        verify(repository,never()).save(any());
    }
    @Test void rejectsParticipantOutsideTeam() {
        when(remote.getTeamMembers(3L)).thenReturn(List.of(
                new HackathonClient.MemberInfo("99","other@example.test","other-sub","CHEF")));
        assertThatThrownBy(()->service.create(request,identity("PARTICIPANT"))).isInstanceOf(ResponseStatusException.class);
        verify(repository,never()).save(any());
    }
    @Test void rejectsTeamMemberWhoIsNotTheLeader() {
        when(remote.getTeam(3L)).thenReturn(new HackathonClient.TeamInfo(3L,"Team","other-sub"));
        when(remote.getTeamMembers(3L)).thenReturn(List.of(
                new HackathonClient.MemberInfo("12","participant@example.test","participant-sub","MEMBRE")));
        assertThatThrownBy(()->service.create(request,identity("PARTICIPANT")))
                .isInstanceOf(ResponseStatusException.class);
        verify(repository,never()).save(any());
    }
    @Test void ignoresUnrelatedNumericFieldsInMembership() {
        when(remote.getTeamMembers(3L)).thenReturn(List.of(
                new HackathonClient.MemberInfo("99","other@example.test","other-sub","MEMBRE")));
        assertThatThrownBy(()->service.create(request,identity("PARTICIPANT"))).isInstanceOf(ResponseStatusException.class);
    }
    @Test void internalReadAndPatchRequireCredential() {
        assertThatThrownBy(()->service.getById("s1",null,null)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(()->service.updateStatus("s1",StatutSoumission.EXECUTEE,null,null)).isInstanceOf(ResponseStatusException.class);
        assertThat(service.getById("s1",null,"internal-secret").code()).isEqualTo("print(1)");
        service.updateStatus("s1",StatutSoumission.EXECUTEE,"internal-secret",null);
        assertThat(stored.getStatut()).isEqualTo(StatutSoumission.EXECUTEE);
    }
    @Test void acceptsMS5RoleAndRejectsMS4Role() {
        assertThat(service.getById("s1",identity("MS5"),null).id()).isEqualTo("s1");
        service.updateStatus("s1",StatutSoumission.EXECUTEE,null,identity("MS5"));
        assertThatThrownBy(()->service.updateStatus("s1",StatutSoumission.ERREUR,null,identity("MS4")))
                .isInstanceOf(ResponseStatusException.class);
    }
    @Test void stopsRetryingAfterTenPublishFailures() {
        doThrow(new AmqpException("broker unavailable")).when(rabbit).convertAndSend(anyString(),anyString(),
                any(ExecutionTrigger.class),any(MessagePostProcessor.class));
        stored.setRetryCount(9);
        service.retryDispatch(stored);
        assertThat(stored.getRetryCount()).isEqualTo(10);
        assertThat(stored.getStatut()).isEqualTo(StatutSoumission.ERREUR);
    }
}
