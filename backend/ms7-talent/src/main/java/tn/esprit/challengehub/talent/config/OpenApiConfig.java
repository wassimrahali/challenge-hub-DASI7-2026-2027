package tn.esprit.challengehub.talent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI talentApi() {
        return new OpenAPI().info(new Info()
                .title("ChallengeHub - Talent API")
                .version("1.0")
                .description("Gestion des portfolios et du recrutement des participants."));
    }
}