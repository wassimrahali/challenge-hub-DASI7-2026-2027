package tn.esprit.challengehub.talent.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.esprit.challengehub.talent.document.Portfolio;


@Service
public class SecurityAccessService {

    public boolean canViewPortfolio(Authentication authentication, Portfolio portfolio) {
        return isAdmin(authentication)
                || isOwner(authentication, portfolio.getUserId())
                || (portfolio.isVisible() && isRecruiter(authentication));
    }

    public boolean isOwnerOrAdmin(Authentication authentication, String userId) {
        return isAdmin(authentication) || isOwner(authentication, userId);
    }

    public boolean isRecruiterOrAdmin(Authentication authentication) {
        return isAdmin(authentication) || hasAuthority(authentication, "ROLE_ORGANISATEUR");
    }

    public boolean canRecruitForEnterprise(Authentication authentication, String entrepriseId) {
        return isAdmin(authentication)
                || (hasAuthority(authentication, "ROLE_ORGANISATEUR")
                && isOwner(authentication, entrepriseId));
    }

    public boolean isInternalServiceOrAdmin(Authentication authentication) {
        return isAdmin(authentication)
                || hasAuthority(authentication, "ROLE_MS6");
    }

    private boolean isAdmin(Authentication authentication) {
        return hasAuthority(authentication, "ROLE_ADMIN");
    }

    private boolean isRecruiter(Authentication authentication) {
        return hasAuthority(authentication, "ROLE_ORGANISATEUR");
    }

    private boolean isOwner(Authentication authentication, String userId) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return false;
        }
        var token=jwtAuthentication.getToken();
        if(userId.equals(token.getSubject())) return true;
        for (String claim : new String[]{"ms1_user_id", "userId", "user_id"}) {
            Object appId=token.getClaims().get(claim);
            if(appId!=null && userId.equals(String.valueOf(appId))) return true;
        }
        return false;
    }

    private boolean hasAuthority(Authentication authentication, String expected) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(expected::equals);
    }
}
