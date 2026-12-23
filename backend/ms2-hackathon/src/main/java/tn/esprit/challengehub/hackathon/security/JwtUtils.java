package tn.esprit.challengehub.hackathon.security;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.Map;

public final class JwtUtils {

    private JwtUtils() {}

    /** Realm role from Keycloak's realm_access.roles claim. */
    public static boolean hasRole(Jwt jwt, String role) {
        Object realm = jwt.getClaim("realm_access");
        if (realm instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            return roles.stream().anyMatch(r -> role.equals(String.valueOf(r)));
        }
        return false;
    }

    public static String email(Jwt jwt) {
        return jwt.getClaimAsString("email");
    }

    /** MS1 UUID used for persistent business records and portfolio delivery. */
    public static String ms1UserId(Jwt jwt) {
        return jwt.getClaimAsString("ms1_user_id");
    }

    /** Value of the Authorization header to forward to MS1. */
    public static String bearer(Jwt jwt) {
        return "Bearer " + jwt.getTokenValue();
    }
}
