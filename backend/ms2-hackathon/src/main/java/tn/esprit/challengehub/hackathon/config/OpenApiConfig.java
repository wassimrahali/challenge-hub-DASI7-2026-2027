package tn.esprit.challengehub.hackathon.config;

import org.springframework.context.annotation.*;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;

@Configuration
public class OpenApiConfig {
    @Bean OpenAPI api() {
        String issuer="http://localhost:8180/realms/challengehub";
        return new OpenAPI().info(new Info().title("MS2 Hackathons et contrats d’équipes").version("1.1")
            .description("MS3 lit le hackathon. MS4 vérifie inscriptions et membres. MS6 vérifie clôture, équipes et inscriptions avant de transmettre les participations à Talent. Les mutations exigent ORGANISATEUR propriétaire ou ADMIN."))
            .components(new Components().addSecuritySchemes("keycloak-login",new SecurityScheme().type(SecurityScheme.Type.OAUTH2)
                .flows(new OAuthFlows().authorizationCode(new OAuthFlow().authorizationUrl(issuer+"/protocol/openid-connect/auth")
                .tokenUrl(issuer+"/protocol/openid-connect/token").scopes(new Scopes().addString("openid","Connexion Keycloak"))))))
            .addSecurityItem(new SecurityRequirement().addList("keycloak-login",java.util.List.of("openid")));
    }
}
