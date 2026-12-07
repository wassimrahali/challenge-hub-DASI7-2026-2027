package tn.esprit.challengehub.talent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.challengehub.talent.dto.UtilisateurResponse;

@FeignClient(name = "utilisateur-service", path = "/api/utilisateurs")
public interface UtilisateurClient {

    @GetMapping("/{id}")
    UtilisateurResponse getUtilisateur(@PathVariable("id") Long id);
}