package tn.esprit.challengehub.soumission.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "soumissions")
public class Soumission {

    @Id
    private String id;
    private Long hackathonId;
    private Long problemeId;
    private Long equipeId;
    private Long userId;
    private String participantKeycloakId;
    private Langage langage;
    private String code;
    private LocalDateTime dateSoumission;
    private StatutSoumission statut;
    private int retryCount = 0;

    public Soumission() {
    }

    public Soumission(String id, Long hackathonId, Long problemeId, Long equipeId, Long userId,
                      Langage langage, String code, LocalDateTime dateSoumission,
                      StatutSoumission statut) {
        this.id = id;
        this.hackathonId = hackathonId;
        this.problemeId = problemeId;
        this.equipeId = equipeId;
        this.userId = userId;
        this.langage = langage;
        this.code = code;
        this.dateSoumission = dateSoumission;
        this.statut = statut;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getHackathonId() { return hackathonId; }
    public void setHackathonId(Long hackathonId) { this.hackathonId = hackathonId; }
    public Long getProblemeId() { return problemeId; }
    public void setProblemeId(Long problemeId) { this.problemeId = problemeId; }
    public Long getEquipeId() { return equipeId; }
    public void setEquipeId(Long equipeId) { this.equipeId = equipeId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getParticipantKeycloakId() { return participantKeycloakId; }
    public void setParticipantKeycloakId(String participantKeycloakId) {
        this.participantKeycloakId = participantKeycloakId;
    }
    public Langage getLangage() { return langage; }
    public void setLangage(Langage langage) { this.langage = langage; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public LocalDateTime getDateSoumission() { return dateSoumission; }
    public void setDateSoumission(LocalDateTime dateSoumission) { this.dateSoumission = dateSoumission; }
    public StatutSoumission getStatut() { return statut; }
    public void setStatut(StatutSoumission statut) { this.statut = statut; }
    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
}