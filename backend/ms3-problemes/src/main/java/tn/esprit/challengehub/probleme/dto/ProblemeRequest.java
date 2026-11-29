package tn.esprit.challengehub.probleme.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import tn.esprit.challengehub.probleme.entity.Difficulte;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProblemeRequest {

    @NotBlank
    private String titre;

    @NotBlank
    private String description;

    @NotNull
    private Difficulte difficulte;

    @NotNull
    @Positive
    private Integer points;

    @NotNull
    @Positive
    private Integer limiteTemps;

    @NotNull
    @Positive
    private Integer limiteMemoire;

    @NotNull
    @Positive
    private Long hackathonId;
}