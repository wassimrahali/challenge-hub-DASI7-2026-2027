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
        return new HackathonInfo(id, 1L, "EN_COURS");
    }

    @Override
    public List<Map<String, Object>> getInscriptionsByTeam(Long equipeId) {
        return List.of(Map.of("hackathonId", 1L, "equipeId", equipeId));
    }
    @Override
    public List<Map<String, Object>> getTeamMembers(Long equipeId) {
        return List.of(Map.of("utilisateurId", 1L));
    }
}
