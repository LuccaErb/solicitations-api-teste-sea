package com.sea.solicitations.identity.service;

import com.sea.solicitations.shared.error.ErrorCode;
import java.time.Clock;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sea.solicitations.audit.Audit;
import com.sea.solicitations.identity.model.User;
import com.sea.solicitations.identity.repository.UserRepository;
import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.security.Role;

/** Criação de usuários internos (ANALYST/ADMIN) pelo ADMIN. */
@Service
@Transactional
public class AdminUserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AdminUserService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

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

    /**
     * Garante que exista ao menos um ADMIN (sem ele não haveria como criar analistas, já que o
     * cadastro público só cria CLIENT). Retorna true se criou.
     */
    public boolean ensureInitialAdmin(String name, String email, String password) {
        if (users.existsByRole(Role.ADMIN)) {
            return false;
        }
        users.save(User.create(name, email, passwordEncoder.encode(password), Role.ADMIN, Set.of(), clock.instant()));
        return true;
    }
}
