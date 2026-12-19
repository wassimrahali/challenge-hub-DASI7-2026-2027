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

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "probleme_langages", joinColumns = @JoinColumn(name = "probleme_id"))
    @Column(name = "langage", nullable = false)
    private java.util.List<String> langagesAcceptes;

    public java.util.List<String> getLangagesAcceptes() {
        return langagesAcceptes == null || langagesAcceptes.isEmpty()
                ? java.util.List.of("PYTHON", "JAVA") : java.util.List.copyOf(langagesAcceptes);
    }

    private Integer limiteTemps;

    private Integer limiteMemoire;

    @Column(nullable = false)
    private Long hackathonId;
}