package tn.esprit.challengehub.execution.feign;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class InternalApiSecurity {
    @Bean
    SecurityFilterChain internalApi(HttpSecurity http,
            @Value("${execution.feign.internal-token:}") String token,
            @Value("${spring.security.oauth2.client.registration.problemes.client-id:}") String clientId,
            @Value("${soumission.internal-token:}") String soumissionToken,
            @Value("${classement.internal-token:}") String classementToken)
            throws Exception {
        if ((!clientId.isBlank() || !soumissionToken.isBlank() || !classementToken.isBlank()) && token.isBlank()) {
            throw new IllegalStateException("Jeton interne MS5 requis pour activer les appels authentifiés via Feign");
        }
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        if (!token.isBlank()) {
            byte[] expected = token.getBytes(StandardCharsets.UTF_8);
            http.addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                        FilterChain chain) throws ServletException, IOException {
                    String supplied = request.getHeader("X-MS5-Internal-Token");
                    if (supplied == null || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.UTF_8))) {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        return;
                    }
                    chain.doFilter(request, response);
                }
            }, AuthorizationFilter.class);
        }
        return http.build();
    }
}
