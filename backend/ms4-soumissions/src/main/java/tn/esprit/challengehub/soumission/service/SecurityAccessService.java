package tn.esprit.challengehub.soumission.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

@Service
public class SecurityAccessService {

    public Optional<Long> userId(Authentication authentication) {
        if (!(authentication != null && authentication.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }

        Map<String, Object> claims = jwt.getClaims();
        for (String claim : new String[]{"userId", "user_id", "id"}) {
            Object value = claims.get(claim);
            if (value instanceof Number number) {
                return Optional.of(number.longValue());
            }
            if (value instanceof String text) {
                try {
                    return Optional.of(Long.parseLong(text));
                } catch (NumberFormatException ignored) {
                    return Optional.empty();
                }
            }
        }
        try {
            return Optional.of(Long.parseLong(jwt.getSubject()));
        } catch (NumberFormatException | NullPointerException ignored) {
            return Optional.empty();
        }
    }

    public Optional<String> ms1UserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.ofNullable(jwt.getClaimAsString("ms1_user_id"));
        }
        return Optional.empty();
    }

    public Optional<String> keycloakId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.ofNullable(jwt.getSubject());
        }
        return Optional.empty();
    }

    public boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(("ROLE_" + role)::equals);
    }
}
