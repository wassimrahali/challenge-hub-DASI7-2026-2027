package tn.esprit.challengehub.soumission.config;

import org.springframework.cloud.openfeign.CircuitBreakerNameResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.lang.reflect.Method;

@Configuration
public class FeignCircuitBreakerConfig {

    @Bean
    CircuitBreakerNameResolver circuitBreakerNameResolver() {
        return (clientName, target, method) -> switch (clientName) {
            case "hackathon-service" -> "hackathonService";
            case "probleme-service" -> "problemeService";
            case "execution-service" -> "executionService";
            default -> defaultName(clientName, method);
        };
    }

    private String defaultName(String clientName, Method method) {
        return clientName + "_" + method.getName();
    }
}
