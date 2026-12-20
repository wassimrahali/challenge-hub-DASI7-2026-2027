package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "classement-service", configuration = ClassementClient.InternalToken.class)
public interface ClassementClient {
    @PostMapping("/api/classements/scores")
    void envoyerScore(@RequestBody JsonNode score);
    @GetMapping("/api/classements/{id}")
    JsonNode lire(@PathVariable("id") String id);
    class InternalToken {
        @Bean
        RequestInterceptor classementToken(@Value("${classement.internal-token:}") String token) {
            return template -> {
                if (!token.isBlank()) template.header("X-Internal-Token", token);
            };
        }
    }
}
