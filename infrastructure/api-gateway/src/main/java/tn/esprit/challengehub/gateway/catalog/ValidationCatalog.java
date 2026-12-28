package tn.esprit.challengehub.gateway.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** A focused demonstration view of the real contracts; never proxies or executes a business action. */
@RestController
public class ValidationCatalog {
    private final ApplicationCatalog catalog;
    private final JsonNode guide;
    public ValidationCatalog(ApplicationCatalog catalog, ObjectMapper json) throws IOException {
        this.catalog = catalog;
        try (var input = new ClassPathResource("validation-guide.json").getInputStream()) {
            this.guide = json.readTree(input);
        }
    }
    @GetMapping("/openapi/validation.json")
    public Mono<ObjectNode> validation() {
        return catalog.application().map(document -> {
            ObjectNode result = document.deepCopy();
            result.withObject("/info").put("title", guide.path("title").asText())
                    .put("description", guide.path("description").asText());
            var schemes = result.withObject("/components/securitySchemes");
            JsonNode keycloak = schemes.path("Keycloak").deepCopy();
            schemes.removeAll(); schemes.set("Keycloak", keycloak);
            var security = result.putArray("security");
            security.addObject().putArray("Keycloak").add("openid");
            var tags = result.putArray("tags");
            guide.path("sections").forEach(section -> tags.add(section.deepCopy()));
            ObjectNode paths = result.putObject("paths");
            guide.path("operations").fields().forEachRemaining(entry -> {
                String[] key = entry.getKey().split(" ", 2);
                String method = key[0], path = key[1];
                JsonNode source = document.path("paths").path(path).path(method);
                if (!source.isObject()) throw new IllegalStateException("Contrat de validation absent : " + entry.getKey());
                ObjectNode operation = source.deepCopy();
                JsonNode metadata = entry.getValue();
                operation.putArray("tags").add(metadata.path("section").asText());
                operation.put("summary", metadata.path("summary").asText());
                operation.put("description", metadata.path("description").asText()
                        + "\n\n**Compte :** `" + metadata.path("account").asText() + "`. "
                        + "Les contrôles restent appliqués par la Gateway et le microservice.");
                operation.set("security", security.deepCopy());
                if (metadata.has("body")) {
                    operation.withObject("/requestBody/content/application~1json").set("example", metadata.get("body"));
                }
                operation.path("parameters").forEach(parameter -> {
                    String name = parameter.path("name").asText();
                    if (metadata.path("parameters").has(name)) {
                        ObjectNode argument = (ObjectNode) parameter;
                        argument.remove("examples");
                        argument.set("example", metadata.path("parameters").get(name));
                        if (argument.get("schema") instanceof ObjectNode schema) schema.remove("examples");
                    }
                });
                paths.withObject("/" + path.replace("~", "~0").replace("/", "~1")).set(method, operation);
            });
            return result;
        });
    }
}
