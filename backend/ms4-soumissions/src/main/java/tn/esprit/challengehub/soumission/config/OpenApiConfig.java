package tn.esprit.challengehub.soumission.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI soumissionOpenApi(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        return new OpenAPI().info(new Info()
                .title("ChallengeHub Soumission API")
                .version("1.0")
                .description("JWT Keycloak requis pour les appels utilisateur. Le chef d'équipe soumet ; "
                        + "les lectures vérifient le propriétaire ou les permissions métier. "
                        + "Les appels internes MS5 utilisent un jeton partagé, jamais un mot de passe utilisateur."))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
                        .addSecuritySchemes("Keycloak", new SecurityScheme().type(SecurityScheme.Type.OAUTH2)
                                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                                        .authorizationUrl(issuer + "/protocol/openid-connect/auth")
                                        .tokenUrl(issuer + "/protocol/openid-connect/token")
                                        .scopes(new Scopes().addString("openid", "Connexion Keycloak"))))))
                .addSecurityItem(new SecurityRequirement().addList("Keycloak", "openid"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
