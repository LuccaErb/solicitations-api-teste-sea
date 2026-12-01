package com.sea.solicitations.application.service;

import static com.sea.solicitations.support.Fixtures.CLOCK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.sea.solicitations.application.service.AdminUserService.CreateUserCommand;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;
import com.sea.solicitations.infrastructure.persistence.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    UserRepository users;

    @Mock
    PasswordEncoder passwordEncoder;

    AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(users, passwordEncoder, CLOCK);
    }

    static CreateUserCommand analyst(String email, String... ufs) {
        return new CreateUserCommand("Analista", email, "Senha@123", Role.ANALYST, Set.of(ufs));
    }

    @Test
    void should_CreateAnalystWithCoverage_When_DataIsValid() {
        when(passwordEncoder.encode("Senha@123")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = service.create(analyst("ana@sea.local", "sp"));

        assertEquals(Role.ANALYST, created.getRole());
        assertEquals(Set.of("SP"), created.getCoverageUfs());
        assertEquals("hash", created.getPasswordHash());
    }

    @Test
    void should_RejectCreation_When_RoleIsClient() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(
                new CreateUserCommand("Cli", "cli@test.com", "Senha@123", Role.CLIENT, Set.of())));

        assertEquals(ErrorCode.INVALID_ROLE, ex.getError());
        verifyNoInteractions(users);
    }

    @Test
    void should_ReturnConflict_When_EmailIsAlreadyRegistered() {
        when(users.existsByEmail("ana@sea.local")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(analyst("ANA@sea.local", "SP")));

        assertEquals(HttpStatus.CONFLICT, ex.getError().status());
        verify(users, never()).save(any());
    }

    @Test
    void should_CreateInitialAdmin_When_ThereIsNoAdmin() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);
        when(passwordEncoder.encode("Admin@123")).thenReturn("hash");

        assertTrue(service.ensureInitialAdmin("Admin", "admin@sea.local", "Admin@123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals(Role.ADMIN, saved.getValue().getRole());
    }

    @Test
    void should_NotCreateInitialAdmin_When_AnAdminAlreadyExists() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(true);

        assertFalse(service.ensureInitialAdmin("Admin", "admin2@sea.local", "Admin@123"));

        verify(users, never()).save(any());
    }
}
