package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "hackathon-service")
public interface HackathonsClient {
    @GetMapping("/api/hackathons/{id}")
    JsonNode lire(@PathVariable("id") String id);
}
