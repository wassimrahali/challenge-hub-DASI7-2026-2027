package tn.esprit.challengehub.probleme.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "hackathon-service")
public interface HackathonClient {
    @GetMapping("/api/hackathons/{id}")
    HackathonOwner findById(@PathVariable("id") Long id);

    record HackathonOwner(String organisateurId, String organisateurSub) {}
}
