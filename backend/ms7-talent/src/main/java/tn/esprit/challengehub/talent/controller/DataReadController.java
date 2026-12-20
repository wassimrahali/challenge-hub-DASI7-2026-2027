package tn.esprit.challengehub.talent.controller;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import tn.esprit.challengehub.talent.document.*;
import tn.esprit.challengehub.talent.service.DataReadService;

@RestController
@Validated
@Tag(name="Consultation des données",description="Lectures MongoDB sans envoi d’email ni modification des données.")
public class DataReadController {
    private final DataReadService data;
    public DataReadController(DataReadService data) { this.data=data; }

    @GetMapping("/api/portfolios")
    @Operation(summary="Base MongoDB : lister les portfolios enregistrés",
        description="ADMIN : tous les portfolios. ORGANISATEUR : portfolios visibles et le sien. Autres utilisateurs : leurs propres portfolios. Filtres appliqués avant pagination. Les participations proviennent de MS6 après validation du classement, pas de chaque exécution MS5.")
    public List<Portfolio> portfolios(Authentication authentication,
            @RequestParam(required=false) @Size(min=1,max=128) String userId,
            @RequestParam(required=false) @Positive Long hackathonId,
            @RequestParam(defaultValue="50") @Min(1) @Max(100) int limit,
            @RequestParam(defaultValue="0") @Min(0) int offset) {
        return data.portfolios(authentication,userId,hackathonId,limit,offset);
    }

    @GetMapping("/api/recrutements/historique")
    @Operation(summary="Base MongoDB : lister les candidatures et leur état de contact",
        description="ADMIN : toutes les candidatures. Un candidat voit les siennes. Un ORGANISATEUR voit également celles de son entreprise. PRESELECTIONNE signifie en attente d’envoi ; CONTACTE indique un email envoyé. La lecture ne déclenche pas d’email.")
    public List<Candidature> candidatures(Authentication authentication,
            @RequestParam(required=false) @Size(min=1,max=128) String userId,
            @RequestParam(required=false) @Size(min=1,max=128) String entrepriseId,
            @RequestParam(required=false) @Positive Long hackathonId,
            @RequestParam(required=false) StatutCandidature statut,
            @RequestParam(defaultValue="50") @Min(1) @Max(100) int limit,
            @RequestParam(defaultValue="0") @Min(0) int offset) {
        return data.candidatures(authentication,userId,entrepriseId,hackathonId,statut,limit,offset);
    }
}
