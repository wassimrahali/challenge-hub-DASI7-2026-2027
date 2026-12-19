package tn.esprit.challengehub.hackathon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "hackathons")
public class Hackathon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titre;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private String organisateurId;

    /** Keycloak subject (JWT sub) of the organizer who created it. Used for ownership checks. */
    @Column(name = "organisateur_sub")
    private String organisateurSub;

    private String dateDebut;
    private Integer dureeHeures;
    private Integer tailleMaxEquipe;
    private Double prix;

    @Enumerated(EnumType.STRING)
    private StatutHackathon statut = StatutHackathon.BROUILLON;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getOrganisateurId() { return organisateurId; }
    public void setOrganisateurId(String organisateurId) { this.organisateurId = organisateurId; }
    public String getOrganisateurSub() { return organisateurSub; }
    public void setOrganisateurSub(String organisateurSub) { this.organisateurSub = organisateurSub; }
    public String getDateDebut() { return dateDebut; }
    public void setDateDebut(String dateDebut) { this.dateDebut = dateDebut; }
    public Integer getDureeHeures() { return dureeHeures; }
    public void setDureeHeures(Integer dureeHeures) { this.dureeHeures = dureeHeures; }
    public Integer getTailleMaxEquipe() { return tailleMaxEquipe; }
    public void setTailleMaxEquipe(Integer tailleMaxEquipe) { this.tailleMaxEquipe = tailleMaxEquipe; }
    public Double getPrix() { return prix; }
    public void setPrix(Double prix) { this.prix = prix; }
    public StatutHackathon getStatut() { return statut; }
    public void setStatut(StatutHackathon statut) { this.statut = statut; }
}
