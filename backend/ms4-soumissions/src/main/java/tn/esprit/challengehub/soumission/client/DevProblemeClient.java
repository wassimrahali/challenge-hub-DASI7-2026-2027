package tn.esprit.challengehub.soumission.client;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.challengehub.soumission.document.Langage;

import java.util.List;

@Component
@Primary
@Profile("dev")
public class DevProblemeClient implements ProblemeClient {

    @Override
    public ProblemeInfo getProbleme(Long id) {
        return new ProblemeInfo(id, 1L, List.of(Langage.values()));
    }
}
