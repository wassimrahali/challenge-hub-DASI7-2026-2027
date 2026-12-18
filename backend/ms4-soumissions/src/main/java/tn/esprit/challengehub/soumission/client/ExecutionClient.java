package tn.esprit.challengehub.soumission.client;

import org.springframework.cloud.openfeign.FeignClient;
import tn.esprit.challengehub.soumission.config.ExecutionClientAuthConfig;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;

@FeignClient(name = "execution-service", configuration = ExecutionClientAuthConfig.class)
public interface ExecutionClient {

    @GetMapping("/api/executions/meilleures")
    List<ExecutionResult> getBestExecutions(@RequestParam("problemeId") Long problemeId);

    @PostMapping("/api/executions")
    ExecutionAccepted startExecution(@RequestBody ExecutionRequest request);

    record ExecutionRequest(String soumissionId) {
    }

    record ExecutionAccepted(String soumissionId, String statut) {
    }

    record ExecutionResult(
            String soumissionId,
            String statut,
            String verdict,
            BigDecimal pourcentage,
            Long dureeMs,
            String executeeLe) {
    }
}