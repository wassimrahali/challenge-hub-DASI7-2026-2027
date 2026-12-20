package tn.esprit.challengehub.talent.document;

public class Participation {

    private Long hackathonId;
    private Long equipeId;
    public Long getEquipeId() { return equipeId; }
    public void setEquipeId(Long value) { equipeId=value; }
    private String titreHackathon;
    private int rang;
    private double score;
    private int problemesResolus;

    public Participation() {
    }

    public Participation(Long hackathonId, String titreHackathon, int rang, double score, int problemesResolus) {
        this.hackathonId = hackathonId;
        this.titreHackathon = titreHackathon;
        this.rang = rang;
        this.score = score;
        this.problemesResolus = problemesResolus;
    }

    public Long getHackathonId() {
        return hackathonId;
    }

    public void setHackathonId(Long hackathonId) {
        this.hackathonId = hackathonId;
    }

    public String getTitreHackathon() {
        return titreHackathon;
    }

    public void setTitreHackathon(String titreHackathon) {
        this.titreHackathon = titreHackathon;
    }

    public int getRang() {
        return rang;
    }

    public void setRang(int rang) {
        this.rang = rang;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }

    public int getProblemesResolus() {
        return problemesResolus;
    }

    public void setProblemesResolus(int problemesResolus) {
        this.problemesResolus = problemesResolus;
    }
}