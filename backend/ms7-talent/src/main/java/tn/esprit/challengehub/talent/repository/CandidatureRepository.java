package tn.esprit.challengehub.talent.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.challengehub.talent.document.Candidature;

public interface CandidatureRepository extends MongoRepository<Candidature, String> {

    boolean existsByUserIdAndHackathonId(Long userId, Long hackathonId);
}