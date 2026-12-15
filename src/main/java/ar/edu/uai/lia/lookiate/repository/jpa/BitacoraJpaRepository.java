package ar.edu.uai.lia.lookiate.repository.jpa;

import ar.edu.uai.lia.lookiate.model.BitacoraEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface BitacoraJpaRepository extends JpaRepository<BitacoraEntry, String>,
        JpaSpecificationExecutor<BitacoraEntry> {
}
