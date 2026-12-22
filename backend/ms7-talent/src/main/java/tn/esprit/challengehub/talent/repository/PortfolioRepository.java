package tn.esprit.challengehub.talent.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.challengehub.talent.document.Portfolio;

import java.util.List;
import java.util.Optional;

public interface PortfolioRepository extends MongoRepository<Portfolio, String> {

    @org.springframework.data.mongodb.repository.Query("{'$expr':{'$eq':[{'$toString':'$userId'},?0]}}")
    Optional<Portfolio> findByUserId(String userId);

    List<Portfolio> findAllByVisibleTrue();
}