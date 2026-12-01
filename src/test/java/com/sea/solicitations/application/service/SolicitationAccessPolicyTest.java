package com.sea.solicitations.application.service;

import static com.sea.solicitations.support.Fixtures.ADDRESS_RJ;
import static com.sea.solicitations.support.Fixtures.ADDRESS_SP;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.sea.solicitations.application.search.SearchScope;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.solicitation.Solicitation;
import com.sea.solicitations.domain.solicitation.SolicitationStatus;
import com.sea.solicitations.support.Fixtures;

class SolicitationAccessPolicyTest {

    final SolicitationAccessPolicy policy = new SolicitationAccessPolicy();

    @Nested
    class ReviewAccess {

        final Solicitation sp = Fixtures.submitted(UUID.randomUUID(), ADDRESS_SP);
        final Solicitation rj = Fixtures.submitted(UUID.randomUUID(), ADDRESS_RJ);

        @Test
        void should_AllowReview_When_UfIsInsideAnalystCoverage() {
            assertDoesNotThrow(() -> policy.assertCanReview(Fixtures.analyst("SP"), sp));
            assertEquals(ErrorCode.UF_OUT_OF_COVERAGE, assertThrows(BusinessException.class,
                    () -> policy.assertCanReview(Fixtures.analyst("SP"), rj)).getError());
        }

        @Test
        void should_DenyReview_When_SolicitationIsDraftOrUserIsClient() {
            Solicitation draft = Fixtures.completeDraft(UUID.randomUUID(), ADDRESS_SP);
            assertEquals(ErrorCode.SOLICITATION_NOT_FOUND, assertThrows(BusinessException.class,
                    () -> policy.assertCanReview(Fixtures.analyst("SP"), draft)).getError());
            assertEquals(ErrorCode.REVIEW_NOT_ALLOWED, assertThrows(BusinessException.class,
                    () -> policy.assertCanReview(Fixtures.client(), sp)).getError());
        }

        @Test
        void should_AllowReview_When_UserIsAdmin() {
            assertDoesNotThrow(() -> policy.assertCanReview(Fixtures.admin(), rj));
        }
    }

    @Nested
    class ForcedUfOnSearch {

        @Test
        void should_RestrictSearchToCoverage_When_AnalystSendsNoState() {
            SearchScope scope = policy.searchScope(Fixtures.analyst("SP", "RJ"), null, null);
            assertEquals(Set.of("SP", "RJ"), scope.states());
            assertTrue(scope.excludeDrafts());
            assertFalse(scope.matchesNothing());
        }

        @Test
        void should_UseWholeCoverage_When_AnalystAsksForUfOutsideCoverage() {
            SearchScope scope = policy.searchScope(Fixtures.analyst("SP", "MG"), "RJ", null);
            assertEquals(Set.of("SP", "MG"), scope.states());
            assertFalse(scope.matchesNothing());
        }

        @Test
        void should_NarrowSearchToState_When_AnalystAsksForUfInsideCoverage() {
            assertEquals(Set.of("RJ"), policy.searchScope(Fixtures.analyst("SP", "RJ"), "RJ", null).states());
        }

        @Test
        void should_MatchNothing_When_AnalystHasNoCoverageOrAsksForDrafts() {
            assertTrue(policy.searchScope(Fixtures.analyst(), null, null).matchesNothing());
            assertTrue(policy.searchScope(Fixtures.analyst("SP"), null, SolicitationStatus.DRAFT).matchesNothing());
        }

        @Test
        void should_NotRestrictUfs_When_UserIsAdmin() {
            SearchScope all = policy.searchScope(Fixtures.admin(), null, null);
            assertNull(all.states());
            assertFalse(all.excludeDrafts());
            assertEquals(Set.of("BA"), policy.searchScope(Fixtures.admin(), "BA", null).states());
        }

        @Test
        void should_MatchNothing_When_UserIsClient() {
            assertTrue(policy.searchScope(Fixtures.client(), null, null).matchesNothing());
        }
    }
}
