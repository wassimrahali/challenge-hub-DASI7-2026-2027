package tn.esprit.challengehub.talent.client.auth;

import feign.RequestInterceptor;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

/** Deliberately not component-scanned: authentication is scoped to UtilisateurClient. */
public class Ms1ClientAuth {
    @Bean
    RequestInterceptor ms1ServiceAuthentication(
            @Value("${talent.ms1.token-uri}") String tokenUri,
            @Value("${talent.ms1.client-id}") String clientId,
            @Value("${talent.ms1.client-secret}") String clientSecret) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        var tokens = new Tokens(RestClient.builder().requestFactory(factory).build(), tokenUri, clientId, clientSecret);
        return request -> request.header(HttpHeaders.AUTHORIZATION, tokens.authorization());
    }

    static final class Tokens {
        private final RestClient http;
        private final String uri, clientId, secret;
        private String token;
        private Instant expires = Instant.EPOCH;
        Tokens(RestClient http, String uri, String clientId, String secret) {
            this.http = http; this.uri = uri; this.clientId = clientId; this.secret = secret;
        }
        synchronized String authorization() {
            if (token != null && Instant.now().isBefore(expires)) return "Bearer " + token;
            if (secret == null || secret.isBlank()) throw new IllegalStateException("Compte MS7 → MS1 non configuré");
            var form = new LinkedMultiValueMap<String, String>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", clientId);
            form.add("client_secret", secret);
            var started = Instant.now();
            var response = http.post().uri(uri).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(TokenResponse.class);
            if (response == null || response.access_token() == null || response.access_token().isBlank()
                    || response.expires_in() <= 0) throw new IllegalStateException("Réponse OAuth MS7 invalide");
            token = response.access_token();
            expires = started.plusSeconds(Math.max(0, response.expires_in() - 30));
            return "Bearer " + token;
        }
    }
    record TokenResponse(String access_token, long expires_in) {}
}
