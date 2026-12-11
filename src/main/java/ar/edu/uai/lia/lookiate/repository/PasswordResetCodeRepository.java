package ar.edu.uai.lia.lookiate.repository;

import ar.edu.uai.lia.lookiate.model.PasswordResetCode;

import java.util.List;
import java.util.Optional;

public interface PasswordResetCodeRepository extends Repository<PasswordResetCode, String> {

    /** Códigos todavía no usados del usuario. */
    List<PasswordResetCode> findPendingByUser(String userId);

    /** El último código pedido por el usuario (usado o no). */
    Optional<PasswordResetCode> findLatestByUser(String userId);
}
