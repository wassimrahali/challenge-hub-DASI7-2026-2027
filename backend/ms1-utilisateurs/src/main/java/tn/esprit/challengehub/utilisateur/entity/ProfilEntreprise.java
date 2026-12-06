package tn.esprit.challengehub.utilisateur.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "profils_entreprise")
@Getter
@Setter
@NoArgsConstructor
public class ProfilEntreprise {
    @Id
    @Column(name = "utilisateur_id", length = 36)
    private String id;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;

    @Column(name = "nom_entreprise", nullable = false, length = 160)
    private String nomEntreprise;

    @Column(length = 120)
    private String secteur;

    @Column(name = "site_web", length = 500)
    private String siteWeb;

    @Column(nullable = false)
    private boolean validee;
}
