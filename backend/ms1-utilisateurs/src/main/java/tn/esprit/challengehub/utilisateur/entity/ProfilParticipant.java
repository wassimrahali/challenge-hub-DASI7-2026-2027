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
@Table(name = "profils_participant")
@Getter
@Setter
@NoArgsConstructor
public class ProfilParticipant {
    @Id
    @Column(name = "utilisateur_id", length = 36)
    private String id;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;

    @Column(length = 160)
    private String ecole;

    @Column(name = "github_url", length = 500)
    private String githubUrl;

    @Column(length = 2000)
    private String bio;
}
