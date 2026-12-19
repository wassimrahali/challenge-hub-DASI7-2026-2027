package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "soumission-service", configuration = SoumissionsClient.InternalToken.class)
public interface SoumissionsClient {
    @GetMapping("/api/soumissions/{id}")
    JsonNode lire(@PathVariable("id") String id);

    @PatchMapping("/api/soumissions/{id}/statut")
    void modifierStatut(@PathVariable("id") String id, @RequestBody JsonNode statut);

    class InternalToken {
        @Bean
        RequestInterceptor soumissionsToken(@Value("${soumission.internal-token:}") String token) {
            return template -> {
                if (!token.isBlank()) {
                    template.header("X-Internal-Token", token);
                }
            };
        }
    }
}
