package com.sea.solicitations.application.service;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.application.security.AuthenticatedUser;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;
import com.sea.solicitations.infrastructure.audit.Audit;
import com.sea.solicitations.infrastructure.persistence.UserRepository;

@Service
@Transactional
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Audit(action = "USER_REGISTER", targetType = "USER", targetId = "#result?.id")
    public User register(String name, String email, String password) {
        if (users.existsByEmail(User.normalizeEmail(email))) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        return users.save(User.create(name, email, passwordEncoder.encode(password), Role.CLIENT, Set.of(),
                clock.instant()));
    }

    @Transactional(readOnly = true)
    public User authenticate(String email, String password) {
        return users.findByEmail(User.normalizeEmail(email))
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser loadAuthenticatedUser(UUID userId) {
        return users.findById(userId)
                .map(u -> new AuthenticatedUser(u.getId(), u.getEmail(), u.getRole(), u.getCoverageUfs()))
                .orElseThrow(() -> new BusinessException(ErrorCode.TOKEN_USER_NOT_FOUND));
    }
}
