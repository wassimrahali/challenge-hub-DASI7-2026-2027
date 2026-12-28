package tn.esprit.challengehub.talent.client.auth;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class Ms1ClientAuthTests {
    @Test void obtainsServiceTokenAndReusesItUntilExpiry() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://identity.test/token")).andExpect(method(HttpMethod.POST))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("grant_type=client_credentials"),
                        org.hamcrest.Matchers.containsString("client_id=talent-ms1"))))
                .andRespond(withSuccess("{\"access_token\":\"test-token\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
        var tokens = new Ms1ClientAuth.Tokens(builder.build(), "https://identity.test/token", "talent-ms1", "test-secret");
        assertThat(tokens.authorization()).isEqualTo("Bearer test-token");
        assertThat(tokens.authorization()).isEqualTo("Bearer test-token");
        server.verify();
    }
    @Test void refusesMissingSecretBeforeCallingKeycloak() {
        var tokens = new Ms1ClientAuth.Tokens(RestClient.create(), "https://identity.test/token", "talent-ms1", "");
        assertThatThrownBy(tokens::authorization).isInstanceOf(IllegalStateException.class);
    }
    @Test void failedTokenRequestIsRetriedOnNextAttempt() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://identity.test/token")).andRespond(withServerError());
        server.expect(requestTo("https://identity.test/token"))
                .andRespond(withSuccess("{\"access_token\":\"retry-token\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
        var tokens = new Ms1ClientAuth.Tokens(builder.build(), "https://identity.test/token", "talent-ms1", "test-secret");
        assertThatThrownBy(tokens::authorization).isInstanceOf(org.springframework.web.client.RestClientException.class);
        assertThat(tokens.authorization()).isEqualTo("Bearer retry-token");
        server.verify();
    }
}
