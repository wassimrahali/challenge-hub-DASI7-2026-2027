package tn.esprit.challengehub.soumission;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tn.esprit.challengehub.soumission.config.SecurityConfig;

/** Security-chain regression; business ownership checks remain in SoumissionApplicationTests. */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {SecurityConfig.class, SecurityBoundaryTests.Config.class})
@TestPropertySource(properties = "soumission.internal-token=test-ms4-ms5-secret")
class SecurityBoundaryTests {
    @Configuration @EnableWebSecurity @EnableWebMvc
    static class Config {
        @Bean JwtDecoder jwtDecoder() { return mock(JwtDecoder.class); }
        @Bean ProbeController probeController() { return new ProbeController(); }
    }
    @RestController
    static class ProbeController {
        @GetMapping("/api/soumissions/{id}") String read(@PathVariable String id) { return id; }
        @PatchMapping("/api/soumissions/{id}/statut") String status(@PathVariable String id) { return id; }
        @GetMapping("/api/soumissions/meilleures") String best() { return "[]"; }
        @PostMapping("/api/soumissions") String create() { return "accepted"; }
        @GetMapping("/v3/api-docs") String docs() { return "{}"; }
    }
    @Autowired WebApplicationContext context;
    @Autowired JwtDecoder decoder;
    MockMvc mvc;
    @BeforeEach void setup() {
        reset(decoder);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean(FilterChainProxy.class)).build();
        when(decoder.decode("participant-jwt")).thenReturn(jwt("PARTICIPANT"));
        when(decoder.decode("organizer-jwt")).thenReturn(jwt("ORGANISATEUR"));
        when(decoder.decode("invalid-jwt")).thenThrow(new BadJwtException("invalid"));
    }
    private Jwt jwt(String role) {
        return Jwt.withTokenValue("test").header("alg", "RS256").subject("user-sub")
                .claim("realm_access", Map.of("roles", List.of(role)))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build();
    }
    @Test void anonymousCannotReachAnyBusinessRoute() throws Exception {
        mvc.perform(get("/api/soumissions/known")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/soumissions/unknown")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/soumissions/meilleures")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/soumissions")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/soumissions/known/statut")).andExpect(status().isUnauthorized());
    }
    @Test void invalidJwtAndInternalSecretsAreRejected() throws Exception {
        mvc.perform(get("/api/soumissions/known").header("Authorization", "Bearer invalid-jwt"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/soumissions/known").header("X-Internal-Token", "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/soumissions/known/statut").header("X-MS5-Internal-Token", "wrong"))
                .andExpect(status().isUnauthorized());
    }
    @Test void ms5CanReadAndCallbackUsingEitherSupportedHeader() throws Exception {
        for (String header : List.of("X-Internal-Token", "X-MS5-Internal-Token")) {
            mvc.perform(get("/api/soumissions/known").header(header, "test-ms4-ms5-secret"))
                    .andExpect(status().isOk());
            mvc.perform(patch("/api/soumissions/known/statut").header(header, "test-ms4-ms5-secret"))
                    .andExpect(status().isOk());
        }
    }
    @Test void internalSecretDoesNotGrantUserActions() throws Exception {
        mvc.perform(post("/api/soumissions").header("X-Internal-Token", "test-ms4-ms5-secret"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/soumissions/meilleures").header("X-Internal-Token", "test-ms4-ms5-secret"))
                .andExpect(status().isUnauthorized());
    }
    @Test void jwtRolesStillGateCreationAndBestSolutions() throws Exception {
        mvc.perform(post("/api/soumissions").header("Authorization", "Bearer participant-jwt"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/soumissions").header("Authorization", "Bearer organizer-jwt"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/soumissions/meilleures").header("Authorization", "Bearer participant-jwt"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/soumissions/meilleures").header("Authorization", "Bearer organizer-jwt"))
                .andExpect(status().isOk());
    }
    @Test void schemaRemainsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
