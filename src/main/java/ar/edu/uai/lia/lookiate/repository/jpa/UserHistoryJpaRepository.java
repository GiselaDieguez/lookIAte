package ar.edu.uai.lia.lookiate.repository.jpa;

import ar.edu.uai.lia.lookiate.model.UserHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserHistoryJpaRepository extends JpaRepository<UserHistory, String> {

    List<UserHistory> findByUserIdOrderByVersionDesc(String userId);

    Optional<UserHistory> findFirstByUserIdOrderByVersionDesc(String userId);

    Optional<UserHistory> findByUserIdAndVersion(String userId, int version);
}
