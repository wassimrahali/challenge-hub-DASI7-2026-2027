package tn.esprit.challengehub.soumission.config;

import feign.RequestInterceptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

public class ExecutionClientAuthConfig {

    @Bean
    @ConditionalOnExpression(
            "!'${spring.security.oauth2.client.registration.ms5.client-secret:}'.trim().isEmpty()")
    RequestInterceptor executionServiceToken(
            ClientRegistrationRepository registrations,
            OAuth2AuthorizedClientService clients) {
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials()
                .build());
        return template -> {
            var client = manager.authorize(OAuth2AuthorizeRequest
                    .withClientRegistrationId("ms5")
                    .principal("soumission-service")
                    .build());
            if (client == null) {
                throw new IllegalStateException("MS5 Keycloak service token is unavailable");
            }
            template.header("Authorization", "Bearer " + client.getAccessToken().getTokenValue());
        };
    }
}
