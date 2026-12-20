package tn.esprit.challengehub.hackathon.entity;

import jakarta.persistence.*;

@Entity
@Table(name="equipes")
public class Equipe {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="hackathon_id",nullable=false)
    private Long hackathonId;
    @Column(nullable=false)
    private String nom;
    public Long getId() { return id; }
    public void setId(Long value) { id=value; }
    public Long getHackathonId() { return hackathonId; }
    public void setHackathonId(Long value) { hackathonId=value; }
    public String getNom() { return nom; }
    public void setNom(String value) { nom=value; }
}
