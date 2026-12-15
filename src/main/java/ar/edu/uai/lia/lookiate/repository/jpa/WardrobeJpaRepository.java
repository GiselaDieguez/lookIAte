package ar.edu.uai.lia.lookiate.repository.jpa;

import ar.edu.uai.lia.lookiate.model.Wardrobe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WardrobeJpaRepository extends JpaRepository<Wardrobe, String> {

    List<Wardrobe> findByUser_UserId(String userId);
}
