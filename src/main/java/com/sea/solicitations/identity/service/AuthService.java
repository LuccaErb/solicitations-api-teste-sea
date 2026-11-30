package com.sea.solicitations.identity.service;

import com.sea.solicitations.shared.error.ErrorCode;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sea.solicitations.audit.Audit;
import com.sea.solicitations.identity.model.User;
import com.sea.solicitations.identity.repository.UserRepository;
import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.shared.security.Role;

/** Cadastro público, verificação de credenciais e carga do usuário autenticado. */
@Service
@Transactional
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** Auto-cadastro: sempre cria CLIENT (o perfil nunca vem do request). */
    @Audit(action = "USER_REGISTER", targetType = "USER", targetId = "#result?.id")
    public User register(String name, String email, String password) {
        if (users.existsByEmail(User.normalizeEmail(email))) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        return users.save(User.create(name, email, passwordEncoder.encode(password), Role.CLIENT, Set.of(),
                clock.instant()));
    }

    /** Mesma mensagem para e-mail inexistente e senha errada (não revela quais e-mails existem). */
    @Transactional(readOnly = true)
    public User authenticate(String email, String password) {
        return users.findByEmail(User.normalizeEmail(email))
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
    }

    /**
     * Carrega o usuário do token a partir do banco (e não só das claims), para que mudanças de
     * perfil/coverage valham imediatamente.
     */
    @Transactional(readOnly = true)
    public AuthenticatedUser loadAuthenticatedUser(UUID userId) {
        return users.findById(userId)
                .map(u -> new AuthenticatedUser(u.getId(), u.getEmail(), u.getRole(), u.getCoverageUfs()))
                .orElseThrow(() -> new BusinessException(ErrorCode.TOKEN_USER_NOT_FOUND));
    }
}
