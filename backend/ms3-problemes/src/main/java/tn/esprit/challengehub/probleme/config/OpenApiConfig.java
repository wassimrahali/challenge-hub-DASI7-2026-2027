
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
                        .bearerFormat("JWT"))
                        .addSecuritySchemes("keycloak-login",new SecurityScheme().type(SecurityScheme.Type.OAUTH2)
                            .flows(new io.swagger.v3.oas.models.security.OAuthFlows().authorizationCode(
                                new io.swagger.v3.oas.models.security.OAuthFlow().authorizationUrl("http://localhost:8180/realms/challengehub/protocol/openid-connect/auth")
                                .tokenUrl("http://localhost:8180/realms/challengehub/protocol/openid-connect/token")
                                .scopes(new io.swagger.v3.oas.models.security.Scopes().addString("openid","Connexion Keycloak"))))))
                .addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement().addList("keycloak-login",java.util.List.of("openid")))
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
