package tn.esprit.challengehub.talent.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.challengehub.talent.document.Candidature;

public interface CandidatureRepository extends MongoRepository<Candidature, String> {

    @org.springframework.data.mongodb.repository.Query("{'$expr':{'$eq':[{'$toString':'$entrepriseId'},?0]}}")
    java.util.List<Candidature> findByEntrepriseId(String entrepriseId);

    @org.springframework.data.mongodb.repository.Query(value="{'hackathonId':?1,'$expr':{'$eq':[{'$toString':'$userId'},?0]}}",exists=true)
    boolean existsByUserIdAndHackathonId(String userId, Long hackathonId);
}