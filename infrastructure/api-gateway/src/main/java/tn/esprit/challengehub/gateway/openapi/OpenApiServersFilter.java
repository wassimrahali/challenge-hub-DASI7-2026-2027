package tn.esprit.challengehub.gateway.openapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Set;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Keep individual Swagger definitions on the browser's Gateway origin, not Docker hostnames. */
@Component
public class OpenApiServersFilter implements GlobalFilter, Ordered {
    private static final Set<String> DOCUMENTS = Set.of(
            "/user-service/v3/api-docs", "/hackathon-service/v3/api-docs",
            "/probleme-service/v3/api-docs", "/soumission-service/v3/api-docs",
            "/execution-service/openapi.json", "/classement-service/openapi.json",
            "/talent-service/v3/api-docs");
    private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete", "head", "options", "trace");
    private final ModifyResponseBodyGatewayFilterFactory responses;
    private final ObjectMapper json;
    public OpenApiServersFilter(ModifyResponseBodyGatewayFilterFactory responses, ObjectMapper json) {
        this.responses = responses; this.json = json;
    }
    @Override public int getOrder() { return -2; }
    @Override public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (exchange.getRequest().getMethod() != HttpMethod.GET
                || !DOCUMENTS.contains(exchange.getRequest().getPath().value())) return chain.filter(exchange);
        var config = new ModifyResponseBodyGatewayFilterFactory.Config();
        config.setRewriteFunction(String.class, String.class, (request, body) -> {
            if (body == null) return Mono.empty();
            if (request.getResponse().getStatusCode() != null
                    && !request.getResponse().getStatusCode().is2xxSuccessful()) return Mono.just(body);
            return Mono.fromCallable(() -> {
                JsonNode document = json.readTree(body);
                if (!(document instanceof ObjectNode root) || !root.has("openapi")) return body;
                root.putArray("servers").addObject().put("url", "/").put("description", "API Gateway");
                root.path("paths").elements().forEachRemaining(path -> {
                    if (path instanceof ObjectNode item) {
                        item.remove("servers");
                        METHODS.forEach(method -> {
                            if (item.get(method) instanceof ObjectNode operation) operation.remove("servers");
                        });
                    }
                });
                return json.writeValueAsString(root);
            });
        });
        return responses.apply(config).filter(exchange, chain);
    }
}
