package tn.esprit.challengehub.gateway.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.*;
import com.netflix.appinfo.InstanceInfo;
import com.netflix.discovery.EurekaClient;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Configuration
class CatalogHttp {
    @Bean @LoadBalanced WebClient.Builder catalogWebClientBuilder() { return WebClient.builder(); }
}

@RestController
public class ApplicationCatalog {
    record Service(String id,String name,String discovery,String docs,int port,String description) { }
    static final List<Service> SERVICES=List.of(
        new Service("MS1","Utilisateurs","user-service","/v3/api-docs",8081,"Profils et entreprises en base. Appelé par MS2 pour vérifier les membres et par Talent pour le contact."),
        new Service("MS2","Hackathons et équipes","hackathon-service","/v3/api-docs",8082,"Hackathons, équipes, membres, inscriptions et statuts. MS2 consulte MS1 via Eureka. Les comptes ORGANISATEUR pilotent le hackathon ; les PARTICIPANT créent leur équipe et l’inscrivent. Les lectures internes sont réservées MS4/MS6."),
        new Service("MS3","Problèmes et tests","probleme-service","/v3/api-docs",8083,"MS3 vérifie MS2 via Feign, conserve problèmes et tests, publie sur RabbitMQ. Les tests cachés sont protégés. Les exemples publics excluent les tests cachés."),
        new Service("MS4","Soumissions","soumission-service","/v3/api-docs",8084,"POST vérifie MS2 (statut, inscription et membres) et MS3 (problème/langage), enregistre la soumission puis déclenche MS5. Conserver l’identifiant retourné."),
        new Service("MS5","Exécution","execution-service","/openapi.json",8085,"Évaluation locale, Feign MS3 seul, MS3 + MS6, RabbitMQ et historique MySQL. /requests publie une soumission MS4 réelle. Les identifiants générés par /evaluate/{id}/score ne créent pas de document MS4."),
        new Service("MS6","Classement","classement-service","/openapi.json",8086,"Reçoit MS5, lit les points MS3, garde le meilleur score, vérifie clôture/inscriptions/membres MS2 et transmet les participations à MS7 avec JWT MS6. Publie sur RabbitMQ."),
        new Service("MS7","Talent et recrutement","talent-service","/v3/api-docs",8087,"Reçoit les participations validées MS6, consulte MS6 pour les filtres, lit MS1 pour l’email et contacte SMTP. MongoDB et reprises persistantes. SMTP local : Mailpit, aucun email externe.")
    );
    private final WebClient http;
    private final ObjectMapper json;
    private final EurekaClient registry;
    private final String issuer;
    public ApplicationCatalog(@Qualifier("catalogWebClientBuilder") WebClient.Builder builder,ObjectMapper json,EurekaClient registry,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        this.http=builder.build();this.json=json;this.registry=registry;this.issuer=issuer;
    }
    private String tag(Service service) { return service.id()+" · "+service.name(); }
    private Mono<JsonNode> read(Service service,String path) {
        return http.get().uri("http://"+service.discovery()+path).retrieve().bodyToMono(JsonNode.class).timeout(Duration.ofSeconds(12));
    }
    @GetMapping("/openapi/application.json")
    public Mono<ObjectNode> application() {
        return Flux.fromIterable(SERVICES).flatMap(service->read(service,service.docs())
            .map(doc->Map.entry(service,doc)).onErrorMap(ex->new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Documentation indisponible : "+service.id()+". Vérifier son état Docker/Eureka.",ex)),4)
            .collectList().map(this::assemble);
    }
    private ObjectNode assemble(List<Map.Entry<Service,JsonNode>> documents) {
        ObjectNode root=json.createObjectNode();root.put("openapi","3.1.0");
        root.putObject("info").put("title","ChallengeHub · Application complète") .put("version","1.0")
            .put("description","## Un Swagger pour les 7 microservices\n"
                +"1. **Authorize → Keycloak** : client `challengehub-swagger`, secret vide, scope openid.\n"
                +"2. Choisir le compte adapté : `organisateur-demo` (MS2/MS3, validation MS6, recrutement MS7), `candidat-demo` (soumission MS4 et portfolio), `execution-demo` (tests MS5 et lecture des scores).\n"
                +"3. **00 · Parcours et infrastructure → GET /api/platform/scenarios** fournit les étapes, JSON et vérifications.\n"
                +"4. Chaque section MS expose ses opérations et la lecture de sa base. Les identifiants d’exemple ne créent pas automatiquement les prérequis.\n\n"
                +"**Validation du prof** : sélectionner la définition Validation - Communications. Le guide /api/platform/scenarios contient les données prêtes, les JSON et les preuves Feign/RabbitMQ/SMTP. Pour une nouvelle action, conserver les identifiants réellement retournés.\n\n"
                +"**Routes internes** : signalées dans leur résumé. La Gateway les refuse volontairement (403). Elles sont testées par les flux MS4/MS5/MS6, ou depuis le Swagger natif indiqué avec un compte de service autorisé. Aucune protection n’est désactivée.\n\n"
                +"Les tokens expirent après cinq minutes : refaire Authorize en cas de 401. Les mots de passe locaux sont dans infrastructure/.env, jamais dans cette documentation.");
        root.putArray("servers").addObject().put("url","http://localhost:8080").put("description","Gateway · routage Eureka");
        ObjectNode paths=root.putObject("paths"),components=root.putObject("components");
        ObjectNode schemes=components.putObject("securitySchemes");
        ObjectNode oauth=schemes.putObject("Keycloak");oauth.put("type","oauth2");
        ObjectNode flow=oauth.putObject("flows").putObject("authorizationCode");
        flow.put("authorizationUrl",issuer+"/protocol/openid-connect/auth").put("tokenUrl",issuer+"/protocol/openid-connect/token");
        flow.putObject("scopes").put("openid","Connexion Keycloak (PKCE)");
        schemes.putObject("BearerJWT").put("type","http").put("scheme","bearer").put("bearerFormat","JWT");
        ArrayNode security=root.putArray("security");security.addObject().putArray("Keycloak").add("openid");security.addObject().putArray("BearerJWT");
        ArrayNode tags=root.putArray("tags");tags.addObject().put("name","00 · Parcours et infrastructure")
            .put("description","Scénarios avec JSON, état du registre Eureka et tests HTTP des services. Ces lectures ne modifient aucune donnée.");
        documents.sort(Comparator.comparing(entry->entry.getKey().id()));
        for(var entry:documents) {
            Service service=entry.getKey();JsonNode doc=rewrite(entry.getValue(),service.id());
            tags.addObject().put("name",tag(service)).put("description",service.description()+"\n\nSwagger natif : http://localhost:"+service.port()+(service.id().equals("MS5")||service.id().equals("MS6")?"/docs":"/swagger-ui.html"));
            doc.path("components").fields().forEachRemaining(section->{
                ObjectNode target=components.withObject("/"+section.getKey());
                section.getValue().fields().forEachRemaining(item->{
                    if(!section.getKey().equals("securitySchemes")||item.getValue().path("type").asText().equals("apiKey"))
                        target.set(service.id()+"_"+item.getKey(),item.getValue());
                });
            });
            doc.path("paths").fields().forEachRemaining(path->{
                String route=path.getKey();
                if(route.equals("/health")) route="/api/platform/health/"+service.id().toLowerCase();
                ObjectNode target=paths.withObject("/"+route.replace("~","~0").replace("/","~1"));
                final String actualRoute=route;
                path.getValue().fields().forEachRemaining(method->{
                    if(!Set.of("get","post","put","patch","delete","head","options","trace").contains(method.getKey())) {
                        target.set(method.getKey(),method.getValue());return;
                    }
                    if(target.has(method.getKey())) throw new IllegalStateException("Route dupliquée : "+actualRoute);
                    ObjectNode operation=(ObjectNode)method.getValue().deepCopy();
                    operation.put("operationId",service.id()+"_"+operation.path("operationId").asText(method.getKey()+actualRoute.replace('/','_')));
                    operation.putArray("tags").add(tag(service));operation.remove("servers");
                    operation.set("security",security.deepCopy());
                    JsonNode nativeRequirements=method.getValue().path("security");
                    for(JsonNode requirement:nativeRequirements) requirement.fields().forEachRemaining(auth->{
                        if(schemes.path(service.id()+"_"+auth.getKey()).path("type").asText().equals("apiKey"))
                            ((ArrayNode)operation.get("security")).addObject().putArray(service.id()+"_"+auth.getKey());
                    });
                    if(internal(method.getKey(),actualRoute)) {
                        operation.put("summary","Interne · "+operation.path("summary").asText(actualRoute));
                        operation.put("description",operation.path("description").asText()+"\n\n**Route interne : 403 attendu via la Gateway.** Vérifier son effet en lançant le flux public autorisé, puis les lectures de résultat/statut. Pour un appel manuel direct, ouvrir le Swagger natif du service ; un compte de service ou rôle autorisé reste requis.");
                        operation.put("x-internal",true);
                    }
                    ObjectNode responses=operation.withObject("/responses");
                    if(!responses.has("401"))responses.putObject("401").put("description","JWT absent, invalide ou expiré");
                    if(!responses.has("403"))responses.putObject("403").put("description","Rôle/propriétaire non autorisé ou route interne bloquée par la Gateway");
                    target.set(method.getKey(),operation);
                });
            });
        }
        addUtility(paths,"/api/platform/scenarios","GET : parcours, JSON et vérifications par MS",null);
        addUtility(paths,"/api/platform/services","Eureka : services enregistrés et instances UP",null);
        addUtility(paths,"/api/platform/health/{service}","Vérifier la réponse HTTP d’un microservice","service");
        return root;
    }
    private JsonNode rewrite(JsonNode node,String prefix) {
        if(node.isArray()) { ArrayNode out=json.createArrayNode();node.forEach(value->out.add(rewrite(value,prefix)));return out; }
        if(node.isObject()) {
            ObjectNode out=json.createObjectNode();node.fields().forEachRemaining(field->{
                if(field.getKey().equals("$ref")&&field.getValue().isTextual()&&field.getValue().asText().startsWith("#/components/")) {
                    String ref=field.getValue().asText();int split=ref.indexOf('/',13);
                    out.put("$ref",ref.substring(0,split+1)+prefix+"_"+ref.substring(split+1));
                } else out.set(field.getKey(),rewrite(field.getValue(),prefix));
            });return out;
        }
        return node.deepCopy();
    }
    private boolean internal(String method,String path) {
        return (method.equals("patch")&&path.matches("/api/soumissions/[^/]+/statut"))
            || (method.equals("get")&&path.equals("/api/executions/meilleures"))
            || (method.equals("post")&&Set.of("/api/executions","/api/classements/scores","/api/portfolios/participations").contains(path))
            || (method.equals("get")&&(path.matches("/api/problemes/[^/]+/(tests|cas-tests)")||path.matches("/api/problemes/cas-tests/[^/]+")));
    }
    private void addUtility(ObjectNode paths,String path,String summary,String parameter) {
        ObjectNode op=paths.withObject("/"+path.replace("~","~0").replace("/","~1")).putObject("get");
        op.putArray("tags").add("00 · Parcours et infrastructure");op.put("summary",summary);
        op.put("operationId","Platform_"+summary.replaceAll("[^A-Za-z]","_"));
        if(parameter!=null) {
            ObjectNode arg=op.putArray("parameters").addObject();arg.put("name",parameter).put("in","path").put("required",true);
            ObjectNode schema=arg.putObject("schema");schema.put("type","string");ArrayNode values=schema.putArray("enum");SERVICES.forEach(s->values.add(s.id().toLowerCase()));
        }
        ObjectNode responses=op.putObject("responses");
        ObjectNode schema=responses.putObject("200").put("description","Données lues sans mutation")
            .putObject("content").putObject("application/json").putObject("schema");
        if(path.equals("/api/platform/services")) schema.put("type","array").putObject("items").put("type","object").put("additionalProperties",true);
        else schema.put("type","object").put("additionalProperties",true);
        responses.putObject("401").put("description","JWT absent ou expiré");
        responses.putObject("503").put("description","Service indisponible");
    }
    @GetMapping("/api/platform/services")
    public List<Map<String,Object>> services() {
        return SERVICES.stream().map(service->{
            var application=registry.getApplication(service.discovery().toUpperCase(Locale.ROOT));
            long up=application==null?0:application.getInstances().stream().filter(i->i.getStatus()==InstanceInfo.InstanceStatus.UP).count();
            return Map.<String,Object>of("id",service.id(),"nom",service.name(),"eureka",service.discovery(),"instancesUp",up,"enregistre",up>0,
                "note","Présence au registre ; utiliser /api/platform/health/{service} pour vérifier HTTP.");
        }).toList();
    }
    @GetMapping("/api/platform/health/{service}")
    public Mono<JsonNode> health(@PathVariable String service) {
        Service found=SERVICES.stream().filter(s->s.id().equalsIgnoreCase(service)).findFirst()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Service inconnu"));
        return read(found,found.id().equals("MS5")||found.id().equals("MS6")?"/health":"/actuator/health")
            .onErrorMap(ex->new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,found.id()+" ne répond pas correctement",ex));
    }
    @GetMapping("/api/platform/scenarios")
    public Mono<JsonNode> scenarios() {
        return Mono.fromCallable(()->{try(var input=new ClassPathResource("test-scenarios.json").getInputStream()){return json.readTree(input);}});
    }
}
