package tn.esprit.challengehub.probleme.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class HackathonClient {

    private final RestTemplate restTemplate =
            new RestTemplate();

    public void verifierHackathon(Long hackathonId) {

        String url = "http://hackathon-service:8082/api/hackathons/"
                + hackathonId;

        try {
            restTemplate.getForObject(url, Object.class);

        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Hackathon introuvable");

        } catch (RestClientException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Hackathon Service indisponible");
        }
    }
}