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
    @com.fasterxml.jackson.annotation.JsonAlias("limiteTempsMs")
    private Integer limiteTemps;

    @NotNull
    @Positive
    @com.fasterxml.jackson.annotation.JsonAlias("limiteMemoireMo")
    private Integer limiteMemoire;

    private java.util.List<@Pattern(regexp="PYTHON|JAVA") String> langagesAcceptes;

    @NotNull
    @Positive
    private Long hackathonId;
}