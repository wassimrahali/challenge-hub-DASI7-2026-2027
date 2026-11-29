package tn.esprit.challengehub.probleme.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "problemes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Probleme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titre;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulte difficulte;

    private Integer points;

    private Integer limiteTemps;

    private Integer limiteMemoire;

    @Column(nullable = false)
    private Long hackathonId;
}