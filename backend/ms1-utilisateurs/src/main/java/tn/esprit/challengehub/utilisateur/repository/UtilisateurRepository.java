package tn.esprit.challengehub.utilisateur.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.utilisateur.entity.Utilisateur;

import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, String> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, String id);
    Optional<Utilisateur> findByEmailIgnoreCase(String email);
}
