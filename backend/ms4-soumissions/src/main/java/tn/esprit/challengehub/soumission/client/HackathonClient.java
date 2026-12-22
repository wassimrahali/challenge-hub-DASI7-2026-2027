package tn.esprit.challengehub.soumission.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "hackathon-service", primary = false)
public interface HackathonClient {

    @GetMapping("/api/hackathons/{id}")
    HackathonInfo getHackathon(@PathVariable("id") Long id);

    @GetMapping("/api/inscriptions")
    List<Map<String, Object>> getInscriptionsByTeam(@RequestParam("equipeId") Long equipeId);

    @GetMapping("/api/equipes/{equipeId}/membres")
    List<Map<String, Object>> getTeamMembers(@PathVariable("equipeId") Long equipeId);

    record HackathonInfo(Long id, Long organisateurId, String statut) {
    }
}