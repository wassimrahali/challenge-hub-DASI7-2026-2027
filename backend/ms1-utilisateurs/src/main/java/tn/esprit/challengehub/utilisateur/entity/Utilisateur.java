package tn.esprit.challengehub.utilisateur.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "utilisateurs", uniqueConstraints = {
        @UniqueConstraint(name = "uk_utilisateur_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_utilisateur_keycloak_id", columnNames = "keycloak_id")
})
@Getter
@Setter
@NoArgsConstructor
public class Utilisateur {
    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "keycloak_id", length = 64)
    private String keycloakId;

    @Column(nullable = false, length = 120)
    private String nom;

    @Column(nullable = false, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private StatutCompte statut;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @OneToOne(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    private ProfilEntreprise profilEntreprise;

    @OneToOne(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    private ProfilParticipant profilParticipant;

    @PrePersist
    void initialiser() {
        if (id == null) id = UUID.randomUUID().toString();
        if (creeLe == null) creeLe = LocalDateTime.now();
    }
}
