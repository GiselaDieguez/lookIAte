package ar.edu.uai.lia.lookiate.repository.jpa;

import ar.edu.uai.lia.lookiate.model.BackupRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BackupJpaRepository extends JpaRepository<BackupRecord, String> {
}
