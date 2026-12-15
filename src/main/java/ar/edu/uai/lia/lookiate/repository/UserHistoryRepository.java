package ar.edu.uai.lia.lookiate.repository;

import ar.edu.uai.lia.lookiate.model.UserHistory;

import java.util.List;
import java.util.Optional;

public interface UserHistoryRepository extends Repository<UserHistory, String> {

    /** Versiones del usuario, de la más nueva a la más vieja. */
    List<UserHistory> findByUser(String userId);

    Optional<UserHistory> findLatest(String userId);

    Optional<UserHistory> findVersion(String userId, int version);
}
