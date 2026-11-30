package com.sea.solicitations.identity.model;

import com.sea.solicitations.shared.error.ErrorCode;
import static com.sea.solicitations.support.Fixtures.NOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.error.FieldIssue;
import com.sea.solicitations.shared.security.Role;

class UserTest {

    @Test
    void emailIsNormalized() {
        User user = User.create("Ana", "  Ana@SEA.Local ", "hash", Role.CLIENT, Set.of(), NOW);
        assertEquals("ana@sea.local", user.getEmail());
    }

    @Test
    void analystCoverageIsNormalizedToUppercase() {
        User analyst = User.create("Ana", "ana@sea.local", "hash", Role.ANALYST, Set.of("sp", " rj "), NOW);
        assertEquals(Set.of("SP", "RJ"), analyst.getCoverageUfs());
    }

    @Test
    void invalidUfsAreAllReported() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> User.create("Ana", "ana@sea.local", "hash", Role.ANALYST, Set.of("SP", "XX"), NOW));
        assertEquals(ErrorCode.INVALID_COVERAGE, ex.getError());
        assertEquals(List.of(ErrorCode.INVALID_UF.message("XX")), ex.getIssues().stream().map(FieldIssue::message).toList());
    }

    @Test
    void analystWithoutCoverageIsRejected() {
        assertEquals(ErrorCode.ANALYST_COVERAGE_REQUIRED, assertThrows(BusinessException.class,
                () -> User.create("Ana", "ana@sea.local", "hash", Role.ANALYST, Set.of(), NOW)).getError());
        assertEquals(ErrorCode.ANALYST_COVERAGE_REQUIRED, assertThrows(BusinessException.class,
                () -> User.create("Ana", "ana@sea.local", "hash", Role.ANALYST, null, NOW)).getError());
    }

    @Test
    void onlyAnalystsHaveCoverage() {
        assertEquals(ErrorCode.COVERAGE_ONLY_FOR_ANALYSTS, assertThrows(BusinessException.class,
                () -> User.create("Root", "root@sea.local", "hash", Role.ADMIN, Set.of("SP"), NOW)).getError());
        assertEquals(ErrorCode.COVERAGE_ONLY_FOR_ANALYSTS, assertThrows(BusinessException.class,
                () -> User.create("Cli", "cli@test.com", "hash", Role.CLIENT, Set.of("SP"), NOW)).getError());
        assertTrue(User.create("Cli", "cli@test.com", "hash", Role.CLIENT, null, NOW).getCoverageUfs().isEmpty());
    }
}
