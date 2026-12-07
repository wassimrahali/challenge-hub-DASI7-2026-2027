package tn.esprit.challengehub.talent.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.challengehub.talent.document.Portfolio;

import java.util.List;
import java.util.Optional;

public interface PortfolioRepository extends MongoRepository<Portfolio, String> {

    Optional<Portfolio> findByUserId(Long userId);

    List<Portfolio> findAllByVisibleTrue();
}