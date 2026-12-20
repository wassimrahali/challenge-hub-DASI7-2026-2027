package tn.esprit.challengehub.talent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI talentApi(@org.springframework.beans.factory.annotation.Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        return new OpenAPI().components(new io.swagger.v3.oas.models.Components()
                .addSecuritySchemes("keycloak",new io.swagger.v3.oas.models.security.SecurityScheme()
                        .type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
                .addSecuritySchemes("keycloak-login",new io.swagger.v3.oas.models.security.SecurityScheme()
                        .type(io.swagger.v3.oas.models.security.SecurityScheme.Type.OAUTH2)
                        .flows(new io.swagger.v3.oas.models.security.OAuthFlows().authorizationCode(
                            new io.swagger.v3.oas.models.security.OAuthFlow().authorizationUrl(issuer+"/protocol/openid-connect/auth")
                            .tokenUrl(issuer+"/protocol/openid-connect/token")
                            .scopes(new io.swagger.v3.oas.models.security.Scopes().addString("openid","Connexion Keycloak"))))))
                .addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement().addList("keycloak"))
                .addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement().addList("keycloak-login",java.util.List.of("openid")))
                .info(new Info()
                .title("ChallengeHub - Talent API")
                .version("1.0")
                .description("MS6 transmet les participations. MS7 consulte MS6 pour les filtres top et problème résolu, MS1 pour le contact du candidat, puis le serveur SMTP pour envoyer les présélections. Les emails échoués sont repris automatiquement."));
    }
}