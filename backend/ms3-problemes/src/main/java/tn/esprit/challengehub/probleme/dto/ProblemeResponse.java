package tn.esprit.challengehub.probleme.dto;

import lombok.*;
import tn.esprit.challengehub.probleme.entity.Difficulte;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProblemeResponse {

    private Long id;
    private String titre;
    private String description;
    private Difficulte difficulte;
    private Integer points;
    private Integer limiteTemps;
    private Integer limiteMemoire;
    private Long hackathonId;
}