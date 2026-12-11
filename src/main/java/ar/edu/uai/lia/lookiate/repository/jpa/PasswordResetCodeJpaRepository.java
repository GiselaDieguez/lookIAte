package ar.edu.uai.lia.lookiate.repository.jpa;

import ar.edu.uai.lia.lookiate.model.PasswordResetCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PasswordResetCodeJpaRepository extends JpaRepository<PasswordResetCode, String> {

    List<PasswordResetCode> findByUser_UserIdAndUsedAtIsNull(String userId);

    Optional<PasswordResetCode> findFirstByUser_UserIdOrderByCreatedAtDesc(String userId);
}
