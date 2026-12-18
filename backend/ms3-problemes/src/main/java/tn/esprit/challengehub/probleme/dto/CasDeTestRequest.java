
package tn.esprit.challengehub.probleme.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CasDeTestRequest {

    @NotNull
    private String entree;

    @NotNull
    private String sortieAttendue;

    private boolean visible;

    @Positive
    private Integer poids;
}
