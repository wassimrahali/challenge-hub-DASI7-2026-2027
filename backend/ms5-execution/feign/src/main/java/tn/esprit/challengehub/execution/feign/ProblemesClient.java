package tn.esprit.challengehub.execution.feign;

import com.fasterxml.jackson.databind.JsonNode;
import feign.RequestInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "probleme-service", configuration = ProblemesClient.ClientCredentials.class)
public interface ProblemesClient {
    @GetMapping("/api/problemes/{id}")
    JsonNode problem(@PathVariable("id") String id);

    @GetMapping("/api/problemes/{id}/cas-tests")
    JsonNode tests(@PathVariable("id") String id);

    class ClientCredentials {
        @Bean
        RequestInterceptor problemesToken(
                ObjectProvider<ClientRegistrationRepository> registrations,
                ObjectProvider<OAuth2AuthorizedClientService> clients) {
            var repository = registrations.getIfAvailable();
            if (repository == null || repository.findByRegistrationId("problemes") == null) {
                return template -> {};
            }
            var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(repository, clients.getObject());
            manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                    .clientCredentials().build());
            return template -> {
                var client = manager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("problemes")
                        .principal("execution-feign").build());
                if (client == null) {
                    throw new IllegalStateException("Jeton de service MS5 indisponible");
                }
                template.header("Authorization", "Bearer " + client.getAccessToken().getTokenValue());
            };
        }
    }
}
