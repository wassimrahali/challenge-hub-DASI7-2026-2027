package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "soumission-service")
public interface SoumissionsClient {
    @GetMapping("/api/soumissions/{id}")
    JsonNode lire(@PathVariable("id") String id);

    @PatchMapping("/api/soumissions/{id}/statut")
    void modifierStatut(@PathVariable("id") String id, @RequestBody JsonNode statut);
}
