package tn.esprit.challengehub.talent.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.esprit.challengehub.talent.document.Portfolio;

import java.util.Map;
import java.util.Optional;

@Service
public class SecurityAccessService {

    public boolean canViewPortfolio(Authentication authentication, Portfolio portfolio) {
        return isAdmin(authentication)
                || isOwner(authentication, portfolio.getUserId())
                || (portfolio.isVisible() && isRecruiter(authentication));
    }

    public boolean isOwnerOrAdmin(Authentication authentication, Long userId) {
        return isAdmin(authentication) || isOwner(authentication, userId);
    }

    public boolean isRecruiterOrAdmin(Authentication authentication) {
        return isAdmin(authentication) || hasAuthority(authentication, "ROLE_ORGANISATEUR");
    }

    public boolean canRecruitForEnterprise(Authentication authentication, Long entrepriseId) {
        return isAdmin(authentication)
                || (hasAuthority(authentication, "ROLE_ORGANISATEUR")
                && isOwner(authentication, entrepriseId));
    }

    public boolean isInternalServiceOrAdmin(Authentication authentication) {
        return isAdmin(authentication)
                || hasAuthority(authentication, "ROLE_MS6")
                || hasAuthority(authentication, "SCOPE_internal");
    }

    private boolean isAdmin(Authentication authentication) {
        return hasAuthority(authentication, "ROLE_ADMIN");
    }

    private boolean isRecruiter(Authentication authentication) {
        return hasAuthority(authentication, "ROLE_ORGANISATEUR");
    }

    private boolean isOwner(Authentication authentication, Long userId) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return false;
        }
        return extractUserId(jwtAuthentication).map(userId::equals).orElse(false);
    }

    private Optional<Long> extractUserId(JwtAuthenticationToken authentication) {
        Map<String, Object> claims = authentication.getToken().getClaims();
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
            return Optional.of(Long.parseLong(authentication.getToken().getSubject()));
        } catch (NumberFormatException | NullPointerException ignored) {
            return Optional.empty();
        }
    }

    private boolean hasAuthority(Authentication authentication, String expected) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(expected::equals);
    }
}
