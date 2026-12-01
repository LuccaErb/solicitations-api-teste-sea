package com.sea.solicitations.application.service;

import java.time.Clock;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;
import com.sea.solicitations.infrastructure.audit.Audit;
import com.sea.solicitations.infrastructure.persistence.UserRepository;

@Service
@Transactional
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public record CreateUserCommand(String name, String email, String password, Role role, Set<String> coverageUfs) {
    }

    @Audit(action = "ADMIN_CREATE_USER", targetType = "USER", targetId = "#result?.id")
    public User create(CreateUserCommand command) {
        if (command.role() == Role.CLIENT) {
            throw new BusinessException(ErrorCode.INVALID_ROLE);
        }
        if (users.existsByEmail(User.normalizeEmail(command.email()))) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        return users.save(User.create(command.name(), command.email(), passwordEncoder.encode(command.password()),
                command.role(), command.coverageUfs(), clock.instant()));
    }

    public boolean ensureInitialAdmin(String name, String email, String password) {
        if (users.existsByRole(Role.ADMIN)) {
            return false;
        }
        users.save(User.create(name, email, passwordEncoder.encode(password), Role.ADMIN, Set.of(), clock.instant()));
        return true;
    }
}
