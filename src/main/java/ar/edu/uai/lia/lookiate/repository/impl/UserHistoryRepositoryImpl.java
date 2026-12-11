package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.model.UserHistory;
import ar.edu.uai.lia.lookiate.repository.UserHistoryRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.UserHistoryJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserHistoryRepositoryImpl implements UserHistoryRepository {
    private final UserHistoryJpaRepository repository;

    public UserHistoryRepositoryImpl(UserHistoryJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserHistory save(UserHistory entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<UserHistory> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public List<UserHistory> findAll() {
        return repository.findAll();
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    @Override
    public List<UserHistory> findByUser(String userId) {
        return repository.findByUserIdOrderByVersionDesc(userId);
    }

    @Override
    public Optional<UserHistory> findLatest(String userId) {
        return repository.findFirstByUserIdOrderByVersionDesc(userId);
    }

    @Override
    public Optional<UserHistory> findVersion(String userId, int version) {
        return repository.findByUserIdAndVersion(userId, version);
    }
}
