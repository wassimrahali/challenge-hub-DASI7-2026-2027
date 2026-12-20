package tn.esprit.challengehub.hackathon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.challengehub.hackathon.entity.Membre;

public interface MembreRepository extends JpaRepository<Membre,Long> {
    java.util.List<Membre> findByEquipeIdOrderByIdAsc(Long equipeId);
    java.util.List<Membre> findByUtilisateurId(String utilisateurId);
    long countByEquipeId(Long equipeId);
    boolean existsByEquipeIdAndUtilisateurId(Long equipeId,String utilisateurId);
    void deleteByEquipeId(Long equipeId);
}
