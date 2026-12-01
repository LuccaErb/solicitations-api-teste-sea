package com.sea.solicitations.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;

public interface UserRepository extends Repository<User, UUID> {

    User save(User user);

    Optional<User> findById(UUID id);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);
}
