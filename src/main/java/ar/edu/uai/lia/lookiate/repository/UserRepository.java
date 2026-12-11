package ar.edu.uai.lia.lookiate.repository;

import ar.edu.uai.lia.lookiate.model.User;

import java.util.Optional;

public interface UserRepository extends Repository<User, String> {

    /** Login (Fase 6): el email se guarda y se busca en minúsculas. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
