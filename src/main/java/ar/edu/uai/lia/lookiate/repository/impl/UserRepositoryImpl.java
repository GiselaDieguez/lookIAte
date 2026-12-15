package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.audit.UserChangeTracker;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.UserJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepositoryImpl implements UserRepository {
    private final UserJpaRepository repository;
    private final UserChangeTracker changeTracker;

    public UserRepositoryImpl(UserJpaRepository repository, UserChangeTracker changeTracker) {
        this.repository = repository;
        this.changeTracker = changeTracker;
    }

    /** Todo cambio de un usuario pasa por acá: se registra en el control de cambios. */
    @Override
    public User save(User entity) {
        User saved = repository.save(entity);
        changeTracker.recordIfChanged(saved);
        return saved;
    }

    @Override
    public Optional<User> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public List<User> findAll() {
        return repository.findAll();
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email);
    }
}
