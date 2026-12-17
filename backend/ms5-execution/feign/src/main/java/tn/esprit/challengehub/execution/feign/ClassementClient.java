package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "classement-service")
public interface ClassementClient {
    @PostMapping("/api/classements/scores")
    void envoyerScore(@RequestBody JsonNode score);
}
