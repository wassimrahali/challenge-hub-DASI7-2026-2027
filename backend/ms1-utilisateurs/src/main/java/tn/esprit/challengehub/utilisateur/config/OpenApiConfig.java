package tn.esprit.challengehub.utilisateur.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "MS1 - Utilisateurs",
        version = "1.0.0",
        description = "Inscription, consultation des profils et validation des entreprises."
))
public class OpenApiConfig { }
