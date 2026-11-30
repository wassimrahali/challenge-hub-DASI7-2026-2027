package tn.esprit.challengehub.probleme.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.challengehub.probleme.entity.Probleme;
import java.util.List;

@Repository
public interface ProblemeRepository extends JpaRepository<Probleme, Long> {

    List<Probleme> findByHackathonId(Long hackathonId);
}