package tn.esprit.challengehub.soumission.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.challengehub.soumission.document.StatutSoumission;
import tn.esprit.challengehub.soumission.document.Soumission;

import java.time.LocalDateTime;
import java.util.List;

public interface SoumissionRepository extends MongoRepository<Soumission, String> {
    List<Soumission> findByProblemeIdAndStatut(Long problemeId, StatutSoumission statut);
    List<Soumission> findByStatutAndDateSoumissionBefore(
            StatutSoumission statut, LocalDateTime before);
}