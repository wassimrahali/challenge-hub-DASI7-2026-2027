package tn.esprit.challengehub.talent.dto;

import java.util.List;
import jakarta.validation.constraints.*;

public record PortfolioUpdate(
        @NotNull @Size(max=50) List<@NotBlank @Size(max=120) String> badges,
        @NotNull @Size(max=50) List<@NotBlank @Size(max=120) String> competences) {}
