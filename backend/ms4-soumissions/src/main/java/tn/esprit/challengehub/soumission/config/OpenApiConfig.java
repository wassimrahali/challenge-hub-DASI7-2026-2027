package tn.esprit.challengehub.soumission.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI soumissionOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ChallengeHub Soumission API")
                .version("1.0")
                .description("Submission and execution orchestration API"));
    }
}