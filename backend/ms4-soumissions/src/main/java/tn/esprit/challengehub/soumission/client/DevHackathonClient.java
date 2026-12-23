package tn.esprit.challengehub.soumission.client;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@Primary
@Profile("dev")
public class DevHackathonClient implements HackathonClient {

    @Override
    public HackathonInfo getHackathon(Long id) {
        return new HackathonInfo(id, "1", "1", "EN_COURS", "Dev Hackathon");
    }

    @Override
    public RegistrationInfo getInscriptionsByTeam(Long equipeId, Long hackathonId) {
        return new RegistrationInfo(1L, equipeId, hackathonId, null);
    }

    @Override
    public List<MemberInfo> getTeamMembers(Long equipeId) {
        return List.of(new MemberInfo("1", "dev@example.test", "1", "CHEF"));
    }

    @Override
    public TeamInfo getTeam(Long equipeId) {
        return new TeamInfo(equipeId, "Dev team", "1");
    }
}
