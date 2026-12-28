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

    private String entrepriseId;
    private String userId;
    private Long hackathonId;
    private StatutCandidature statut;
    private LocalDateTime dateContact;
    // Persisted by Spring Data; MailRetryScheduler accesses these fields through Criteria/Update.
    @SuppressWarnings("unused")
    private boolean mailPending;
    @SuppressWarnings("unused")
    private LocalDateTime mailNextAttempt;
    @SuppressWarnings("unused")
    private LocalDateTime mailLockedUntil;
    private int mailAttempts;
    public void scheduleMail() { mailPending=true; mailNextAttempt=LocalDateTime.now(); dateContact=null; }
    public int getMailAttempts() { return mailAttempts; }

    public Candidature() {
    }

    public Candidature(String entrepriseId, String userId, Long hackathonId) {
        this.entrepriseId = entrepriseId;
        this.userId = userId;
        this.hackathonId = hackathonId;
        this.statut = StatutCandidature.PRESELECTIONNE;
        this.dateContact = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public String getEntrepriseId() {
        return entrepriseId;
    }

    public String getUserId() {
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
