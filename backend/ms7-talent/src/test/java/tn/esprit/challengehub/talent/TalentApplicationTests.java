package tn.esprit.challengehub.talent;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.client.*;
import tn.esprit.challengehub.talent.document.*;
import tn.esprit.challengehub.talent.dto.*;
import tn.esprit.challengehub.talent.repository.*;
import tn.esprit.challengehub.talent.service.*;

class TalentApplicationTests {
    private Portfolio portfolio(long user,long team,boolean visible) {
        var p=new Portfolio(String.valueOf(user));p.setVisible(visible);
        var participation=new Participation(1L,"Hack",1,100,1);participation.setEquipeId(team);
        p.setParticipations(List.of(participation));return p;
    }
    @Test void filtersVisibleCandidatesUsingMS6RankingAndResolvers() {
        var repo=mock(PortfolioRepository.class);var ranks=mock(ClassementClient.class);
        when(repo.findAllByVisibleTrue()).thenReturn(List.of(portfolio(12,8,true),portfolio(13,9,true),portfolio(14,8,false)));
        when(ranks.getClassement(1L)).thenReturn(List.of(new ClassementClient.Ranking("8",1,100)));
        when(ranks.getEquipesResolveuses(1L,2L)).thenReturn(List.of(8L));
        var service=new PortfolioService(repo,mock(MongoTemplate.class),ranks);
        assertThat(service.findCandidates(1L,1,true,2L)).extracting(CandidatResponse::userId).containsExactly("12");
        verify(ranks).getClassement(1L);verify(ranks).getEquipesResolveuses(1L,2L);
    }
    @Test void privatePortfolioCannotBeRecruited() {
        var repo=mock(PortfolioRepository.class);var applications=mock(CandidatureRepository.class);
        when(repo.findByUserId("12")).thenReturn(Optional.of(portfolio(12,8,false)));
        var service=new RecrutementService(applications,repo);
        assertThatThrownBy(()->service.preselect(new CandidatureRequest("1","12",1L))).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(applications);
    }
    @Test void createsDurableMailRequestAndRejectsDuplicate() {
        var repo=mock(PortfolioRepository.class);var applications=mock(CandidatureRepository.class);
        when(repo.findByUserId("12")).thenReturn(Optional.of(portfolio(12,8,true)));
        when(applications.save(any())).thenAnswer(call->call.getArgument(0));
        var service=new RecrutementService(applications,repo);
        var result=service.preselect(new CandidatureRequest("1","12",1L));
        assertThat(result.getStatut()).isEqualTo(StatutCandidature.PRESELECTIONNE);
        assertThat(result.getDateContact()).isNull();
        when(applications.existsByUserIdAndHackathonId("12",1L)).thenReturn(true);
        assertThatThrownBy(()->service.preselect(new CandidatureRequest("1","12",1L))).isInstanceOf(ResponseStatusException.class);
    }
    @Test void requiresParticipationInRequestedHackathon() {
        var repo=mock(PortfolioRepository.class);var applications=mock(CandidatureRepository.class);
        when(repo.findByUserId("12")).thenReturn(Optional.of(portfolio(12,8,true)));
        var service=new RecrutementService(applications,repo);
        assertThatThrownBy(()->service.preselect(new CandidatureRequest("1","12",99L))).isInstanceOf(ResponseStatusException.class);
        verify(applications,never()).save(any());
    }
    @Test void supportsUuidOwnershipWithoutGrantingOtherUsersAccess() {
        String user="ca6d1162-993f-4b46-a70f-98225dccb000";
        var jwt=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("test").header("alg","RS256")
                .subject("keycloak-id").claim("ms1_user_id",user).build();
        var auth=new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwt);
        var access=new SecurityAccessService();
        assertThat(access.isOwnerOrAdmin(auth,user)).isTrue();
        assertThat(access.isOwnerOrAdmin(auth,"other-user")).isFalse();
        assertThat(access.isInternalServiceOrAdmin(auth)).isFalse();
    }
    @Test void topTeamsIncludesAllVisibleTeammates() {
        var repo=mock(PortfolioRepository.class);var ranks=mock(ClassementClient.class);
        when(repo.findAllByVisibleTrue()).thenReturn(List.of(portfolio(12,8,true),portfolio(13,8,true)));
        when(ranks.getClassement(1L)).thenReturn(List.of(new ClassementClient.Ranking("8",1,100)));
        var service=new PortfolioService(repo,mock(MongoTemplate.class),ranks);
        assertThat(service.findCandidates(1L,1,null,null)).hasSize(2);
    }
}
