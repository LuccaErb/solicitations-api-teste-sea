package com.sea.solicitations.identity.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.sea.solicitations.identity.model.User;
import com.sea.solicitations.shared.security.Role;

/** Spring Data expondo só o que a aplicação usa. E-mails já chegam normalizados (minúsculas). */
public interface UserRepository extends Repository<User, UUID> {

    User save(User user);

    Optional<User> findById(UUID id);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);
}
