
package tn.esprit.challengehub.probleme.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI problemeOpenAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("keycloak", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .info(new Info()
                        .title("ChallengeHub - MS3 Problemes")
                        .description("Communications MS3 : appelle MS2 via OpenFeign/Eureka lors des écritures. "
                                + "Appelé par MS4 pour le problème, MS5 pour les tests protégés et MS6 pour les points. "
                                + "Publie les événements de problèmes sur RabbitMQ avec reprise après panne.")
                        .version("1.0"))
                .servers(List.of(
                        new Server()
                                .url("/")
                                .description("Serveur courant")
                ));
    }
}
