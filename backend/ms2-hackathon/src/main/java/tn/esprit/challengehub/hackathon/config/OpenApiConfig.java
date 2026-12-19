
package tn.esprit.challengehub.hackathon.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.challengehub.hackathon.dto.ErreurResponse;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI openAPI() {

        Components components = new Components()
                .addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("JWT émis par Keycloak (realm challengehub)"));

        ModelConverters.getInstance()
                .readAll(ErreurResponse.class)
                .forEach(components::addSchemas);

        return new OpenAPI()
                .info(new Info()
                        .title("MS2 Hackathon")
                        .version("1.0.0")
                        .description(
                                "Hackathons, équipes, invitations et inscriptions. "
                                + "Les endpoints marqués interne sont appelés "
                                + "par d'autres microservices."
                        ))
                .servers(List.of(
                        new Server()
                                .url("/")
                                .description("Hackathon MS")
                ))
                .components(components)
                .addSecurityItem(
                        new SecurityRequirement().addList("bearerAuth")
                );
    }

    @Bean
    OperationCustomizer erreurResponseCustomizer() {

        return (operation, handlerMethod) -> {

            if (operation.getResponses() != null) {

                operation.getResponses().forEach((code, response) -> {

                    boolean error = code.startsWith("4")
                            || code.startsWith("5");

                    if (error && response.getContent() == null) {

                        response.setContent(
                                new Content().addMediaType(
                                        "application/json",
                                        new MediaType().schema(
                                                new Schema<>()
                                                        .$ref("#/components/schemas/ErreurResponse")
                                        )
                                )
                        );
                    }
                });
            }

            return operation;
        };
    }
}
