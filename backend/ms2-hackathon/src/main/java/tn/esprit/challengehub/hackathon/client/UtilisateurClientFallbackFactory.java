package tn.esprit.challengehub.hackathon.client;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.challengehub.hackathon.exception.ServiceIndisponibleException;
import tn.esprit.challengehub.hackathon.exception.UtilisateurIntrouvableException;

/** 404 from MS1 = unknown user. Anything else (down, timeout, open circuit) = 503. Never "succeeds" silently. */
@Component
public class UtilisateurClientFallbackFactory implements FallbackFactory<UtilisateurClient> {

    private static final Logger log = LoggerFactory.getLogger(UtilisateurClientFallbackFactory.class);

    @Override
    public UtilisateurClient create(Throwable cause) {
        return (id, authorization) -> {
            if (cause instanceof FeignException.NotFound) {
                throw new UtilisateurIntrouvableException(id);
            }
            log.warn("MS1 call failed for user {}: {}", id, cause.toString());
            throw new ServiceIndisponibleException(
                    "Service utilisateurs indisponible, réessayez dans un instant", cause);
        };
    }
}
