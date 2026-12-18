
package tn.esprit.challengehub.probleme.entity;

import jakarta.persistence.*;
import lombok.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.hibernate.annotations.ColumnDefault;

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

    @Column(nullable = false)
    @ColumnDefault("1")
    @Builder.Default
    private int poids = 1;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "probleme_id", nullable = false)
    private Probleme probleme;
}
