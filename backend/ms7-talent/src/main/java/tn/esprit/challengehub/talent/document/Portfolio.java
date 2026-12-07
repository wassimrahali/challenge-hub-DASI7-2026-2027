package tn.esprit.challengehub.talent.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

@Document(collection = "portfolios")
public class Portfolio {

    @Id
    private String id;

    @Indexed(unique = true)
    private Long userId;

    private boolean visible;
    private List<String> badges = new ArrayList<>();
    private List<String> competences = new ArrayList<>();
    private List<Participation> participations = new ArrayList<>();

    public Portfolio() {
    }

    public Portfolio(Long userId) {
        this.userId = userId;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public List<String> getBadges() {
        return badges == null ? List.of() : badges;
    }

    public void setBadges(List<String> badges) {
        this.badges = badges == null ? new ArrayList<>() : new ArrayList<>(badges);
    }

    public List<String> getCompetences() {
        return competences == null ? List.of() : competences;
    }

    public void setCompetences(List<String> competences) {
        this.competences = competences == null ? new ArrayList<>() : new ArrayList<>(competences);
    }

    public List<Participation> getParticipations() {
        return participations == null ? List.of() : participations;
    }

    public void setParticipations(List<Participation> participations) {
        this.participations = participations == null ? new ArrayList<>() : new ArrayList<>(participations);
    }
}