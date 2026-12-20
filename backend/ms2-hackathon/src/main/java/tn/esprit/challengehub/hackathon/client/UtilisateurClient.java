package tn.esprit.challengehub.hackathon.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import tn.esprit.challengehub.hackathon.dto.UtilisateurDto;

/** MS1 (users), resolved by its logical Eureka name. The token is passed explicitly (the circuit breaker runs in another thread). */
@FeignClient(name = "${ms1.service-name:user-service}",
        path = "/api/utilisateurs",
        fallbackFactory = UtilisateurClientFallbackFactory.class)
public interface UtilisateurClient {

    @GetMapping("/{id}")
    UtilisateurDto getById(@PathVariable("id") String id,
                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization);
}
