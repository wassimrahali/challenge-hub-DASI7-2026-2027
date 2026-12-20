package tn.esprit.challengehub.hackathon.entity;

import jakarta.persistence.*;

@Entity
@Table(name="membres", uniqueConstraints=@UniqueConstraint(columnNames={"equipe_id","utilisateur_id"}))
public class Membre {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="equipe_id",nullable=false)
    private Long equipeId;
    @Column(name="utilisateur_id",nullable=false)
    private String utilisateurId;
    private Long userId;
    public Long getId() { return id; }
    public void setId(Long value) { id=value; }
    public Long getEquipeId() { return equipeId; }
    public void setEquipeId(Long value) { equipeId=value; }
    public String getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(String value) { utilisateurId=value; }
    public Long getUserId() { return userId; }
    public void setUserId(Long value) { userId=value; }
}
