package com.sea.solicitations.application.service;

import static com.sea.solicitations.support.Fixtures.CLOCK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.sea.solicitations.application.security.AuthenticatedUser;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;
import com.sea.solicitations.infrastructure.persistence.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository users;

    @Mock
    PasswordEncoder passwordEncoder;

    AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, passwordEncoder, CLOCK);
    }

    static User client(String email, String passwordHash) {
        return User.create("Cliente", email, passwordHash, Role.CLIENT, Set.of(), CLOCK.instant());
    }

    @Test
    void should_CreateClientWithHashedPassword_When_RegisteringPublicly() {
        when(passwordEncoder.encode("Senha@123")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User user = service.register("Cliente", "Cliente@Test.com", "Senha@123");

        assertEquals(Role.CLIENT, user.getRole());
        assertEquals("cliente@test.com", user.getEmail());
        assertEquals("hash", user.getPasswordHash());
        verify(users).save(user);
    }

    @Test
    void should_RejectRegistration_When_EmailExistsIgnoringCase() {
        when(users.existsByEmail("cliente@test.com")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.register("Outro", "CLIENTE@test.com", "Senha@123"));

        assertEquals(ErrorCode.EMAIL_ALREADY_REGISTERED, ex.getError());
        verify(users, never()).save(any());
    }

    @Test
    void should_Authenticate_When_CredentialsAreValidIgnoringEmailCase() {
        User user = client("cliente@test.com", "hash");
        when(users.findByEmail("cliente@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Senha@123", "hash")).thenReturn(true);

        assertEquals(user.getId(), service.authenticate(" Cliente@test.com ", "Senha@123").getId());
    }

    @Test
    void should_ReturnSameError_When_PasswordIsWrongOrEmailIsUnknown() {
        when(users.findByEmail("cliente@test.com")).thenReturn(Optional.of(client("cliente@test.com", "hash")));
        when(users.findByEmail("ninguem@test.com")).thenReturn(Optional.empty());

        BusinessException wrongPassword = assertThrows(BusinessException.class,
                () -> service.authenticate("cliente@test.com", "errada"));
        BusinessException unknown = assertThrows(BusinessException.class,
                () -> service.authenticate("ninguem@test.com", "Senha@123"));

        assertEquals(HttpStatus.UNAUTHORIZED, wrongPassword.getError().status());
        assertEquals(wrongPassword.getMessage(), unknown.getMessage());
    }

    @Test
    void should_LoadUserWithCoverage_When_TokenUserExists() {
        User analyst = User.create("Ana", "ana@sea.local", "x", Role.ANALYST, Set.of("sp", "RJ"), CLOCK.instant());
        when(users.findById(analyst.getId())).thenReturn(Optional.of(analyst));

        AuthenticatedUser loaded = service.loadAuthenticatedUser(analyst.getId());

        assertEquals(Set.of("SP", "RJ"), loaded.coverageUfs());
    }

    @Test
    void should_ReturnUnauthorized_When_TokenUserNoLongerExists() {
        UUID unknownId = UUID.randomUUID();
        when(users.findById(unknownId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.loadAuthenticatedUser(unknownId));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getError().status());
    }
}
