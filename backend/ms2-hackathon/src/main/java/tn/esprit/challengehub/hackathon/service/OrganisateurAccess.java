package tn.esprit.challengehub.hackathon.service;

import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrganisateurAccess {
    public void verify(Long owner) {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        boolean admin=auth!=null && auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ADMIN"));
        if(admin) return;
        if(auth instanceof JwtAuthenticationToken jwt && owner!=null
            && auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ORGANISATEUR"))
            && owner.toString().equals(String.valueOf(jwt.getToken().getClaims().get("userId")))) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Accès réservé à l’organisateur du hackathon");
    }
}
