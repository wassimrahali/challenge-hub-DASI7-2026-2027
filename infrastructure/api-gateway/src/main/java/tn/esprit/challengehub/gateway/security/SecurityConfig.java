package tn.esprit.challengehub.gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        ReactiveJwtAuthenticationConverter jwtAuthenticationConverter =
                new ReactiveJwtAuthenticationConverter();
        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(
                new KeycloakRealmRoleConverter());

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeExchange(exchange -> exchange
                        .pathMatchers(HttpMethod.PATCH, "/api/soumissions/*/statut").denyAll()
                        .pathMatchers(HttpMethod.POST, "/api/executions").denyAll()
                        .pathMatchers(HttpMethod.GET, "/api/executions/meilleures").denyAll()
                        .pathMatchers(HttpMethod.POST, "/api/classements/scores").denyAll()
                        .pathMatchers(HttpMethod.POST, "/api/portfolios/participations").denyAll()
                        .pathMatchers(HttpMethod.GET, "/api/problemes/*/tests", "/api/problemes/*/cas-tests", "/api/problemes/cas-tests/*").denyAll()
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers("/actuator/health", "/actuator/health/**", "/actuator/info",
                                "/eureka/**", "/openapi/application.json", "/openapi/validation.json", "/swagger-ui.html", "/swagger-ui/**",
                                "/webjars/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**",
                                "/user-service/v3/api-docs", "/user-service/v3/api-docs/**",
                                "/hackathon-service/v3/api-docs", "/hackathon-service/v3/api-docs/**",
                                "/probleme-service/v3/api-docs", "/probleme-service/v3/api-docs/**",
                                "/soumission-service/v3/api-docs", "/soumission-service/v3/api-docs/**",
                                "/talent-service/v3/api-docs", "/talent-service/v3/api-docs/**",
                                "/execution-service/openapi.json", "/classement-service/openapi.json")
                        .permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/utilisateurs/inscription").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/hackathons/**", "/api/portfolios/**").permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:4200"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        return exchange -> configuration;
    }
}
