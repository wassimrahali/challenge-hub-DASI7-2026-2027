package tn.esprit.challengehub.soumission.client;

import com.fasterxml.jackson.annotation.JsonAlias;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.challengehub.soumission.document.Langage;

import java.util.List;

@FeignClient(name = "probleme-service", primary = false)
public interface ProblemeClient {

    @GetMapping("/api/problemes/{id}")
    ProblemeInfo getProbleme(@PathVariable("id") Long id);

    record ProblemeInfo(
            Long id,
            Long hackathonId,
            @JsonAlias({"langages", "languages", "acceptedLanguages"})
            List<Langage> langagesAcceptes) {
    }
}
