package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.model.PermissionComponent;
import ar.edu.uai.lia.lookiate.repository.PermissionRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.PermissionJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PermissionRepositoryImpl implements PermissionRepository {
    private final PermissionJpaRepository repository;

    public PermissionRepositoryImpl(PermissionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public PermissionComponent save(PermissionComponent entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<PermissionComponent> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public List<PermissionComponent> findAll() {
        return repository.findAll();
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }
}
