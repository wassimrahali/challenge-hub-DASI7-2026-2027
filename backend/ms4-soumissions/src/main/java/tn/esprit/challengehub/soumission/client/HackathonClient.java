package tn.esprit.challengehub.soumission.client;

import org.springframework.cloud.openfeign.FeignClient;
import tn.esprit.challengehub.soumission.config.ExecutionClientAuthConfig;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "hackathon-service", primary = false, configuration = ExecutionClientAuthConfig.class)
public interface HackathonClient {

    @GetMapping("/api/hackathons/{id}")
    HackathonInfo getHackathon(@PathVariable("id") Long id);

    @GetMapping("/api/inscriptions")
    RegistrationInfo getInscriptionsByTeam(@RequestParam("equipeId") Long equipeId,
                                           @RequestParam("hackathonId") Long hackathonId);

    @GetMapping("/api/equipes/{equipeId}/membres")
    List<MemberInfo> getTeamMembers(@PathVariable("equipeId") Long equipeId);

    @GetMapping("/api/equipes/{equipeId}")
    TeamInfo getTeam(@PathVariable("equipeId") Long equipeId);

    record HackathonInfo(Long id, String organisateurId, String organisateurSub, String statut, String titre) {
    }

    record RegistrationInfo(Long id, Long equipeId, Long hackathonId, String dateInscription) {
    }

    record TeamInfo(Long id, String nom, String chefId) {
    }

    record MemberInfo(String utilisateurId, String email, String sub, String role) {
    }
}