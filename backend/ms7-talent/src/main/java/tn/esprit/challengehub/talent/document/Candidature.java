package tn.esprit.challengehub.talent.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "candidatures")
@CompoundIndex(name = "user_hackathon_unique", def = "{'userId': 1, 'hackathonId': 1}", unique = true)
public class Candidature {

    @Id
    private String id;

    private Long entrepriseId;
    private Long userId;
    private Long hackathonId;
    private StatutCandidature statut;
    private LocalDateTime dateContact;

    public Candidature() {
    }

    public Candidature(Long entrepriseId, Long userId, Long hackathonId) {
        this.entrepriseId = entrepriseId;
        this.userId = userId;
        this.hackathonId = hackathonId;
        this.statut = StatutCandidature.PRESELECTIONNE;
        this.dateContact = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public Long getEntrepriseId() {
        return entrepriseId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getHackathonId() {
        return hackathonId;
    }

    public StatutCandidature getStatut() {
        return statut;
    }

    public LocalDateTime getDateContact() {
        return dateContact;
    }
}