package com.sea.solicitations.solicitation.model;

import com.sea.solicitations.shared.error.ErrorCode;
import static com.sea.solicitations.support.Fixtures.ADDRESS_SP;
import static com.sea.solicitations.support.Fixtures.BASIC_DATA;
import static com.sea.solicitations.support.Fixtures.NOW;
import static com.sea.solicitations.support.Fixtures.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.error.FieldIssue;
import com.sea.solicitations.support.Fixtures;

class SolicitationTest {

    static final UUID CLIENT = UUID.randomUUID();
    static final UUID ANALYST = UUID.randomUUID();

    static List<String> fields(List<FieldIssue> issues) {
        return issues.stream().map(FieldIssue::field).toList();
    }

    static List<Integer> steps(List<FieldIssue> issues) {
        return issues.stream().map(FieldIssue::step).distinct().sorted().toList();
    }

    @Nested
    class Steps {

        @Test
        void newDraftWithCompleteBasicDataGoesToStepTwo() {
            Solicitation s = Fixtures.draft(CLIENT);
            assertEquals(SolicitationStatus.DRAFT, s.getStatus());
            assertEquals(2, s.getCurrentStep());
            assertFalse(s.pendingIssues(TODAY).isEmpty());
        }

        @Test
        void partialBasicDataIsKeptButStepDoesNotAdvance() {
            Solicitation s = Solicitation.newDraft(CLIENT, new BasicData(ServiceType.MAINTENANCE, "Ar", null), TODAY, NOW);

            assertEquals(ServiceType.MAINTENANCE, s.getBasicData().serviceType());
            assertEquals(1, s.getCurrentStep());
            assertTrue(fields(s.pendingIssues(TODAY)).containsAll(List.of("title", "description")));
        }

        @Test
        void currentStepAdvancesAsStepsAreCompleted() {
            Solicitation s = Fixtures.draft(CLIENT);
            s.updateAddress(ADDRESS_SP, TODAY, NOW);
            assertEquals(3, s.getCurrentStep());

            s.updateConfirmation(new Confirmation(Priority.LOW, TODAY, BigDecimal.ZERO, true), TODAY, NOW);
            assertEquals(SolicitationRules.ALL_STEPS_COMPLETE, s.getCurrentStep());
            assertTrue(s.pendingIssues(TODAY).isEmpty());
            assertTrue(s.pendingIssues(TODAY).isEmpty());
        }

        @Test
        void editingAnEarlierStepCanMoveCurrentStepBack() {
            Solicitation s = Fixtures.completeDraft(CLIENT, ADDRESS_SP);
            s.updateBasicData(new BasicData(ServiceType.INSPECTION, null, null), TODAY, NOW);
            assertEquals(1, s.getCurrentStep());
        }

        @Test
        void cannotSkipSteps() {
            Solicitation s = Fixtures.draft(CLIENT);
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> s.updateConfirmation(Fixtures.CONFIRMATION, TODAY, NOW));
            assertEquals(ErrorCode.STEP_LOCKED, ex.getError());
        }

        @Test
        void addressWithoutNumberKeepsStepTwoOpen() {
            Solicitation s = Fixtures.draft(CLIENT);
            s.updateAddress(new Address("01310100", "Av. Paulista", "Bela Vista", "São Paulo", "SP", null, null), TODAY, NOW);
            assertEquals(2, s.getCurrentStep());
            assertEquals(List.of("number"), fields(s.pendingIssues(TODAY).stream().filter(i -> i.step() == 2).toList()));
        }

        @Test
        void addressNotResolvedByCepServiceIsIncomplete() {
            Solicitation s = Fixtures.draft(CLIENT);
            s.updateAddress(new Address("01310100", null, null, null, null, "10", null), TODAY, NOW);
            assertEquals(2, s.getCurrentStep());
        }
    }

    @Nested
    class Rules {

        @Test
        void titleAndDescriptionLengthsAreCheckedAfterTrim() {
            List<FieldIssue> issues = SolicitationRules.basicData(new BasicData(ServiceType.INSPECTION, "  ab  ", "curta"));
            assertEquals(List.of("title", "description"), fields(issues));
        }

        @Test
        void serviceTypeIsRequired() {
            assertEquals(List.of("serviceType"), fields(SolicitationRules.basicData(
                    new BasicData(null, "Título ok", "Descrição com mais de vinte caracteres."))));
        }

        @Test
        void highPriorityRequiresEstimatedValueOfAtLeast100() {
            Confirmation below = new Confirmation(Priority.HIGH, TODAY, new BigDecimal("99.99"), true);
            Confirmation exact = new Confirmation(Priority.HIGH, TODAY, new BigDecimal("100"), true);

            assertEquals(List.of("estimatedValue"), fields(SolicitationRules.confirmation(below, TODAY)));
            assertTrue(SolicitationRules.confirmation(exact, TODAY).isEmpty());
        }

        @Test
        void confirmationRejectsPastDateNegativeValueAndMissingTerms() {
            Confirmation c = new Confirmation(Priority.LOW, TODAY.minusDays(1), new BigDecimal("-1"), false);
            assertEquals(List.of("preferredDate", "estimatedValue", "termsAccepted"),
                    fields(SolicitationRules.confirmation(c, TODAY)));
        }

        @Test
        void emptyConfirmationListsEveryRequiredField() {
            assertEquals(List.of("priority", "preferredDate", "estimatedValue", "termsAccepted"),
                    fields(SolicitationRules.confirmation(Confirmation.EMPTY, TODAY)));
        }
    }

    @Nested
    class Submit {

        @Test
        void submitCompleteDraft() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            assertEquals(SolicitationStatus.SUBMITTED, s.getStatus());
            assertEquals(NOW, s.getSubmittedAt());
            assertTrue(s.pendingIssues(TODAY).isEmpty());
        }

        @Test
        void incompleteDraftIsRejectedWithEveryPendingStep() {
            Solicitation s = Fixtures.draft(CLIENT);
            BusinessException ex = assertThrows(BusinessException.class, () -> s.submit(TODAY, NOW));

            assertEquals(ErrorCode.SUBMISSION_INCOMPLETE, ex.getError());
            assertEquals(List.of(2, 3), steps(ex.getIssues()));
            assertTrue(ex.getMessage().contains("2, 3"));
            assertEquals(SolicitationStatus.DRAFT, s.getStatus());
        }

        @Test
        void preferredDateIsRevalidatedOnSubmit() {
            Solicitation s = Fixtures.completeDraft(CLIENT, ADDRESS_SP); // preferredDate = hoje + 5
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> s.submit(TODAY.plusDays(10), NOW));
            assertEquals(List.of("preferredDate"), fields(ex.getIssues()));
        }

        @Test
        void cannotEditOrResubmitAfterSubmit() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            assertEquals(ErrorCode.SOLICITATION_NOT_EDITABLE,
                    assertThrows(BusinessException.class, () -> s.updateBasicData(BASIC_DATA, TODAY, NOW)).getError());
            assertEquals(ErrorCode.SOLICITATION_NOT_EDITABLE,
                    assertThrows(BusinessException.class, () -> s.submit(TODAY, NOW)).getError());
        }
    }

    @Nested
    class ReviewFlow {

        @Test
        void fullReviewFlow() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            s.startReview(ANALYST, NOW);
            assertEquals(SolicitationStatus.IN_REVIEW, s.getStatus());
            assertEquals(ANALYST, s.getReview().reviewerId());

            s.decide(Decision.APPROVE, "Tudo certo com a solicitação.", ANALYST, false, NOW);
            assertEquals(SolicitationStatus.APPROVED, s.getStatus());
            assertEquals("Tudo certo com a solicitação.", s.getReview().comment());
            assertEquals(NOW, s.getReview().startedAt());
            assertEquals(NOW, s.getReview().decidedAt());
        }

        @Test
        void canDecideDirectlyFromSubmitted() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            s.decide(Decision.REJECT, "Fora do escopo atendido.", ANALYST, false, NOW);
            assertEquals(SolicitationStatus.REJECTED, s.getStatus());
            assertNull(s.getReview().startedAt());
        }

        @Test
        void cannotDecideDraft() {
            Solicitation s = Fixtures.completeDraft(CLIENT, ADDRESS_SP);
            assertEquals(ErrorCode.INVALID_STATUS_TRANSITION, assertThrows(BusinessException.class,
                    () -> s.decide(Decision.APPROVE, "Comentário válido.", ANALYST, false, NOW)).getError());
        }

        @Test
        void finalStatusIsImmutable() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            s.decide(Decision.APPROVE, "Aprovado sem ressalvas.", ANALYST, false, NOW);
            assertTrue(s.getStatus().isFinal());
            assertEquals(ErrorCode.INVALID_STATUS_TRANSITION,
                    assertThrows(BusinessException.class, () -> s.startReview(ANALYST, NOW)).getError());
        }

        @Test
        void anotherAnalystCannotDecideReviewInProgressButAdminCan() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            s.startReview(ANALYST, NOW);
            UUID other = UUID.randomUUID();

            assertEquals(ErrorCode.REVIEW_ASSIGNED_TO_ANOTHER_ANALYST, assertThrows(BusinessException.class,
                    () -> s.decide(Decision.APPROVE, "Comentário válido.", other, false, NOW)).getError());

            s.decide(Decision.APPROVE, "Decisão administrativa.", other, true, NOW);
            assertEquals(SolicitationStatus.APPROVED, s.getStatus());
            assertEquals(other, s.getReview().reviewerId());
        }
    }
}
