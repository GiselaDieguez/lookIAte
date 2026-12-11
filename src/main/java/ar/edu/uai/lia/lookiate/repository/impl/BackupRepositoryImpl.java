package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.model.BackupRecord;
import ar.edu.uai.lia.lookiate.repository.BackupRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.BackupJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class BackupRepositoryImpl implements BackupRepository {
    private final BackupJpaRepository repository;

    public BackupRepositoryImpl(BackupJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public BackupRecord save(BackupRecord entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<BackupRecord> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public List<BackupRecord> findAll() {
        return repository.findAll();
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }
}
