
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
                        .description("Gestion des problemes et des cas de test")
                        .version("1.0"))
                .servers(List.of(
                        new Server()
                                .url("/")
                                .description("Serveur courant")
                ));
    }
}
