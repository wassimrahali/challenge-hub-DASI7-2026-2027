package tn.esprit.challengehub.probleme.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "cas_de_test")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CasDeTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String entree;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String sortieAttendue;

    private boolean visible;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "probleme_id", nullable = false)
    private Probleme probleme;
}