package tn.esprit.challengehub.hackathon.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class SecurityConfig {
    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        var converter=new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            if(jwt.getClaims().get("realm_access") instanceof Map<?,?> access && access.get("roles") instanceof Collection<?> roles)
                return roles.stream().filter(String.class::isInstance).<GrantedAuthority>map(r->new SimpleGrantedAuthority("ROLE_"+r)).toList();
            return List.of();
        });
        return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a->a.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers("/v3/api-docs/**","/swagger-ui/**","/swagger-ui.html","/actuator/health/**","/actuator/info").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/**").permitAll()
                .requestMatchers("/api/**").hasAnyRole("ADMIN","ORGANISATEUR").anyRequest().denyAll())
            .oauth2ResourceServer(s->s.jwt(j->j.jwtAuthenticationConverter(converter))).build();
    }
    @Bean JwtDecoder jwtDecoder(@Value("${keycloak.issuer:http://localhost:8180/realms/challengehub}") String issuer,
                               @Value("${keycloak.jwks:http://localhost:8180/realms/challengehub/protocol/openid-connect/certs}") String jwks) {
        var decoder=NimbusJwtDecoder.withJwkSetUri(jwks).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
            jwt->jwt.getExpiresAt()!=null && jwt.getAudience().contains("hackathon-service")
                ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"))));
        return decoder;
    }
    @Bean @LoadBalanced RestTemplate userServiceHttp() {
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(2000);factory.setReadTimeout(3000);
        return new RestTemplate(factory);
    }
}
