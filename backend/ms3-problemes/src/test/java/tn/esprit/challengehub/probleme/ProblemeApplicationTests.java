package tn.esprit.challengehub.probleme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.challengehub.probleme.client.HackathonClient;
import tn.esprit.challengehub.probleme.messaging.ProblemeEventPublisher;
import tn.esprit.challengehub.probleme.messaging.ProblemeEventRepository;
import tn.esprit.challengehub.probleme.messaging.ProblemeRetryScheduler;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:problemes;MODE=PostgreSQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.rabbitmq.dynamic=false",
        "challengehub.outbox.enabled=false"
})
@AutoConfigureMockMvc
class ProblemeApplicationTests {
    private static final String PROBLEM = """
            {"titre":"Somme","description":"Additionner deux nombres","difficulte":"FACILE",
             "points":100,"limiteTemps":2000,"limiteMemoire":256,"hackathonId":7}
            """;
    private static final String TEST = """
            {"entree":"2 3","sortieAttendue":"5","visible":false,"poids":3}
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate sql;
    @Autowired ProblemeEventRepository events;
    @Autowired ProblemeEventPublisher publisher;

    @MockBean HackathonClient hackathons;
    @MockBean JwtDecoder jwtDecoder;
    @MockBean RabbitTemplate rabbit;

    @BeforeEach
    void setup() {
        sql.update("delete from cas_de_test");
        sql.update("delete from problemes");
        events.deleteAll();
        when(hackathons.findById(7L)).thenReturn(new HackathonClient.HackathonOwner(
                "025c1186-f227-4052-898f-473ac6c11738", "organisateur"));
        token("organisateur", "ORGANISATEUR", 12);
        token("autre", "ORGANISATEUR", 34);
        token("participant", "PARTICIPANT", 56);
        token("execution", "MS5", 0);
    }

    @Test
    void organizerSubjectWorksWithoutLegacyNumericClaims() throws Exception {
        when(jwtDecoder.decode("organisateur")).thenReturn(Jwt.withTokenValue("organisateur").header("alg", "RS256")
                .subject("organisateur").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60))
                .claim("realm_access", Map.of("roles", List.of("ORGANISATEUR"))).build());
        createProblem();
    }

    @Test
    void numericClaimCannotImpersonateTheOrganizerSubject() throws Exception {
        token("usurpateur", "ORGANISATEUR", 12);
        mvc.perform(post("/api/problemes").header("Authorization", "Bearer usurpateur")
                        .contentType("application/json").content(PROBLEM))
                .andExpect(status().isForbidden());
        assertThat(json.readValue("{\"organisateurId\":\"025c1186-f227-4052-898f-473ac6c11738\",\"organisateurSub\":\"organisateur\"}",
                HackathonClient.HackathonOwner.class).organisateurSub()).isEqualTo("organisateur");
    }

    @Test
    void crudProblemeControleLeProprietaireEtEnregistreLesEvenements() throws Exception {
        mvc.perform(post("/api/problemes").contentType("application/json").content(PROBLEM))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/problemes").header("Authorization", "Bearer autre")
                        .contentType("application/json").content(PROBLEM))
                .andExpect(status().isForbidden());
        Long id = createProblem();
        mvc.perform(put("/api/problemes/{id}", id).header("Authorization", "Bearer organisateur")
                        .contentType("application/json").content(PROBLEM.replace("Somme", "Somme modifiée")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.titre").value("Somme modifiée"));
        mvc.perform(get("/api/problemes/{id}", id)).andExpect(status().isOk());
        Long testId = createTest(id, TEST);
        mvc.perform(delete("/api/problemes/{id}", id).header("Authorization", "Bearer organisateur"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/problemes/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/problemes/cas-tests/{id}", testId).header("Authorization", "Bearer execution"))
                .andExpect(status().isNotFound());
        assertThat(events.findAll()).extracting("routingKey")
                .containsExactlyInAnyOrder("problem.created", "problem.updated", "problem.deleted");
    }

    @Test
    void crudCasDeTestMasqueLesCasCachesEtExposeLeContratMS5() throws Exception {
        Long id = createProblem();
        Long testId = createTest(id, TEST);
        createTest(id, TEST.replace("false", "true"));
        mvc.perform(get("/api/problemes/{id}/exemples", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/problemes/{id}/cas-tests", id)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/problemes/{id}/cas-tests", id).header("Authorization", "Bearer participant"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/problemes/cas-tests/{id}", testId).header("Authorization", "Bearer autre"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/problemes/{id}/cas-tests", id).header("Authorization", "Bearer execution"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].poids").value(3))
                .andExpect(jsonPath("$[0].tempsLimiteMs").value(2000))
                .andExpect(jsonPath("$[0].memoireLimiteMb").value(256));
        mvc.perform(put("/api/problemes/cas-tests/{id}", testId).header("Authorization", "Bearer organisateur")
                        .contentType("application/json").content(TEST.replace("\"poids\":3", "\"poids\":4")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.poids").value(4));
        mvc.perform(delete("/api/problemes/cas-tests/{id}", testId).header("Authorization", "Bearer organisateur"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/problemes/cas-tests/{id}", testId).header("Authorization", "Bearer execution"))
                .andExpect(status().isNotFound());
    }

    @Test
    void conserveUnEvenementNonConfirmeEtLeRetenteAvecLeMemeIdentifiant() throws Exception {
        Long problemId = createProblem();
        var eventId = events.findAll().get(0).getId();
        var attempts = new AtomicInteger();
        doAnswer(call -> {
            String exchange = call.getArgument(0);
            Message message = call.getArgument(2);
            CorrelationData confirm = call.getArgument(3);
            assertThat(exchange).isEqualTo("challengehub.problems");
            assertThat(json.readTree(message.getBody()).get("problemeId").asLong()).isEqualTo(problemId);
            assertThat(message.getMessageProperties().getMessageId()).isEqualTo(eventId.toString());
            confirm.getFuture().complete(new CorrelationData.Confirm(attempts.incrementAndGet() == 2, ""));
            return null;
        }).when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
        var scheduler = new ProblemeRetryScheduler(events, publisher);

        scheduler.publishPendingEvents();
        assertThat(events.findById(eventId).orElseThrow().getAttempts()).isEqualTo(1);
        scheduler.publishPendingEvents();
        assertThat(attempts.get()).isEqualTo(1);
        sql.update("update probleme_outbox set next_attempt_at = CURRENT_TIMESTAMP where id = ?", eventId);
        scheduler.publishPendingEvents();
        assertThat(attempts.get()).isEqualTo(2);
        assertThat(events.findById(eventId)).isEmpty();
    }

    private Long createProblem() throws Exception {
        var result = mvc.perform(post("/api/problemes").header("Authorization", "Bearer organisateur")
                        .contentType("application/json").content(PROBLEM))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTest(Long problemId, String body) throws Exception {
        var result = mvc.perform(post("/api/problemes/{id}/cas-tests", problemId)
                        .header("Authorization", "Bearer organisateur").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void token(String name, String role, int userId) {
        when(jwtDecoder.decode(name)).thenReturn(Jwt.withTokenValue(name).header("alg", "RS256")
                .subject(name).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60))
                .claim("userId", userId).claim("realm_access", Map.of("roles", List.of(role))).build());
    }
}
