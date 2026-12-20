package tn.esprit.challengehub.hackathon.entity;

import jakarta.persistence.*;

@Entity
@Table(name="inscriptions", uniqueConstraints=@UniqueConstraint(columnNames={"hackathon_id","equipe_id"}))
public class Inscription {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="hackathon_id",nullable=false)
    private Long hackathonId;
    @Column(name="equipe_id",nullable=false)
    private Long equipeId;
    public Long getId() { return id; }
    public void setId(Long value) { id=value; }
    public Long getHackathonId() { return hackathonId; }
    public void setHackathonId(Long value) { hackathonId=value; }
    public Long getEquipeId() { return equipeId; }
    public void setEquipeId(Long value) { equipeId=value; }
}
