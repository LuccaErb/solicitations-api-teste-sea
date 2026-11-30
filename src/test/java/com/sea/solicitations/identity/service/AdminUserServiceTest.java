package com.sea.solicitations.identity.service;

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

import com.sea.solicitations.identity.model.User;
import com.sea.solicitations.identity.repository.UserRepository;
import com.sea.solicitations.identity.service.AdminUserService.CreateUserCommand;
import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.error.ErrorCode;
import com.sea.solicitations.shared.security.Role;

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
    void createsAnalystWithCoverage() {
        when(passwordEncoder.encode("Senha@123")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = service.create(analyst("ana@sea.local", "sp"));

        assertEquals(Role.ANALYST, created.getRole());
        assertEquals(Set.of("SP"), created.getCoverageUfs());
        assertEquals("hash", created.getPasswordHash());
    }

    @Test
    void adminCannotCreateClients() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(
                new CreateUserCommand("Cli", "cli@test.com", "Senha@123", Role.CLIENT, Set.of())));

        assertEquals(ErrorCode.INVALID_ROLE, ex.getError());
        verifyNoInteractions(users);
    }

    @Test
    void duplicatedEmailIsAConflict() {
        when(users.existsByEmail("ana@sea.local")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(analyst("ANA@sea.local", "SP")));

        assertEquals(HttpStatus.CONFLICT, ex.getError().status());
        verify(users, never()).save(any());
    }

    @Test
    void initialAdminIsCreatedWhenThereIsNone() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);
        when(passwordEncoder.encode("Admin@123")).thenReturn("hash");

        assertTrue(service.ensureInitialAdmin("Admin", "admin@sea.local", "Admin@123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals(Role.ADMIN, saved.getValue().getRole());
    }

    @Test
    void initialAdminIsNotCreatedTwice() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(true);

        assertFalse(service.ensureInitialAdmin("Admin", "admin2@sea.local", "Admin@123"));

        verify(users, never()).save(any());
    }
}
