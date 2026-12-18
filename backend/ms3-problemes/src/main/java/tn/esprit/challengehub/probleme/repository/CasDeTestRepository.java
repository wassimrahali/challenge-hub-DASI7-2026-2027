
package tn.esprit.challengehub.probleme.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.challengehub.probleme.entity.CasDeTest;

import java.util.List;

@Repository
public interface CasDeTestRepository
        extends JpaRepository<CasDeTest, Long> {

    List<CasDeTest> findByProblemeIdOrderByIdAsc(Long problemeId);

    List<CasDeTest> findByProblemeIdAndVisibleTrueOrderByIdAsc(Long problemeId);

    void deleteByProblemeId(Long problemeId);
}
