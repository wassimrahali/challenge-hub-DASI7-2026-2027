package tn.esprit.challengehub.probleme.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.probleme.client.HackathonClient;

@Service
@RequiredArgsConstructor
public class HackathonAccess {
    private final HackathonClient hackathons;

    public void verifyWrite(Long hackathonId) {
        Long ownerId;
        try {
            var hackathon = hackathons.findById(hackathonId);
            if (hackathon == null || hackathon.organisateurId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Réponse MS2 incomplète");
            }
            ownerId = hackathon.organisateurId();
        } catch (FeignException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Hackathon introuvable", exception);
        } catch (FeignException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS2 indisponible", exception);
        }
        if (!hasRole("ADMIN") && !ownerIdMatches(ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé à l’organisateur du hackathon");
        }
    }

    public void verifyTestRead(Long hackathonId) {
        if (!hasRole("ADMIN") && !hasRole("MS5")) {
            verifyWrite(hackathonId);
        }
    }

    private boolean ownerIdMatches(Long ownerId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token) || ownerId == null) {
            return false;
        }
        Object userId = token.getToken().getClaims().get("userId");
        return hasRole("ORGANISATEUR") && ownerId.toString().equals(String.valueOf(userId));
    }

    private boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
    }
}
