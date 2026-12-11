package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.model.PasswordResetCode;
import ar.edu.uai.lia.lookiate.repository.PasswordResetCodeRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.PasswordResetCodeJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PasswordResetCodeRepositoryImpl implements PasswordResetCodeRepository {
    private final PasswordResetCodeJpaRepository repository;

    public PasswordResetCodeRepositoryImpl(PasswordResetCodeJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public PasswordResetCode save(PasswordResetCode entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<PasswordResetCode> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public List<PasswordResetCode> findAll() {
        return repository.findAll();
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    @Override
    public List<PasswordResetCode> findPendingByUser(String userId) {
        return repository.findByUser_UserIdAndUsedAtIsNull(userId);
    }

    @Override
    public Optional<PasswordResetCode> findLatestByUser(String userId) {
        return repository.findFirstByUser_UserIdOrderByCreatedAtDesc(userId);
    }
}
