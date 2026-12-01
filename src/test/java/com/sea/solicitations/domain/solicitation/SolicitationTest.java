package com.sea.solicitations.domain.solicitation;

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

import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.exception.FieldIssue;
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
        void should_GoToStepTwo_When_BasicDataIsComplete() {
            Solicitation s = Fixtures.draft(CLIENT);
            assertEquals(SolicitationStatus.DRAFT, s.getStatus());
            assertEquals(2, s.getCurrentStep());
            assertFalse(s.pendingIssues(TODAY).isEmpty());
        }

        @Test
        void should_KeepDataAndStayOnStepOne_When_BasicDataIsPartial() {
            Solicitation s = Solicitation.newDraft(CLIENT, new BasicData(ServiceType.MAINTENANCE, "Ar", null), TODAY, NOW);

            assertEquals(ServiceType.MAINTENANCE, s.getBasicData().serviceType());
            assertEquals(1, s.getCurrentStep());
            assertTrue(fields(s.pendingIssues(TODAY)).containsAll(List.of("title", "description")));
        }

        @Test
        void should_AdvanceCurrentStep_When_StepsAreCompleted() {
            Solicitation s = Fixtures.draft(CLIENT);
            s.updateAddress(ADDRESS_SP, TODAY, NOW);
            assertEquals(3, s.getCurrentStep());

            s.updateConfirmation(new Confirmation(Priority.LOW, TODAY, BigDecimal.ZERO, true), TODAY, NOW);
            assertEquals(SolicitationRules.ALL_STEPS_COMPLETE, s.getCurrentStep());
            assertTrue(s.pendingIssues(TODAY).isEmpty());
            assertTrue(s.pendingIssues(TODAY).isEmpty());
        }

        @Test
        void should_MoveCurrentStepBack_When_EarlierStepBecomesIncomplete() {
            Solicitation s = Fixtures.completeDraft(CLIENT, ADDRESS_SP);
            s.updateBasicData(new BasicData(ServiceType.INSPECTION, null, null), TODAY, NOW);
            assertEquals(1, s.getCurrentStep());
        }

        @Test
        void should_RejectEdit_When_PreviousStepIsIncomplete() {
            Solicitation s = Fixtures.draft(CLIENT);
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> s.updateConfirmation(Fixtures.CONFIRMATION, TODAY, NOW));
            assertEquals(ErrorCode.STEP_LOCKED, ex.getError());
        }

        @Test
        void should_KeepStepTwoOpen_When_AddressHasNoNumber() {
            Solicitation s = Fixtures.draft(CLIENT);
            s.updateAddress(new Address("01310100", "Av. Paulista", "Bela Vista", "São Paulo", "SP", null, null), TODAY, NOW);
            assertEquals(2, s.getCurrentStep());
            assertEquals(List.of("number"), fields(s.pendingIssues(TODAY).stream().filter(i -> i.step() == 2).toList()));
        }

        @Test
        void should_KeepStepTwoOpen_When_AddressWasNotResolvedByCep() {
            Solicitation s = Fixtures.draft(CLIENT);
            s.updateAddress(new Address("01310100", null, null, null, null, "10", null), TODAY, NOW);
            assertEquals(2, s.getCurrentStep());
        }
    }

    @Nested
    class Rules {

        @Test
        void should_CheckLengthsAfterTrim_When_ValidatingTitleAndDescription() {
            List<FieldIssue> issues = SolicitationRules.basicData(new BasicData(ServiceType.INSPECTION, "  ab  ", "curta"));
            assertEquals(List.of("title", "description"), fields(issues));
        }

        @Test
        void should_ReportServiceType_When_ItIsMissing() {
            assertEquals(List.of("serviceType"), fields(SolicitationRules.basicData(
                    new BasicData(null, "Título ok", "Descrição com mais de vinte caracteres."))));
        }

        @Test
        void should_RequireValueOfAtLeast100_When_PriorityIsHigh() {
            Confirmation below = new Confirmation(Priority.HIGH, TODAY, new BigDecimal("99.99"), true);
            Confirmation exact = new Confirmation(Priority.HIGH, TODAY, new BigDecimal("100"), true);

            assertEquals(List.of("estimatedValue"), fields(SolicitationRules.confirmation(below, TODAY)));
            assertTrue(SolicitationRules.confirmation(exact, TODAY).isEmpty());
        }

        @Test
        void should_ReportIssues_When_DateIsPastValueIsNegativeOrTermsAreNotAccepted() {
            Confirmation c = new Confirmation(Priority.LOW, TODAY.minusDays(1), new BigDecimal("-1"), false);
            assertEquals(List.of("preferredDate", "estimatedValue", "termsAccepted"),
                    fields(SolicitationRules.confirmation(c, TODAY)));
        }

        @Test
        void should_ListEveryRequiredField_When_ConfirmationIsEmpty() {
            assertEquals(List.of("priority", "preferredDate", "estimatedValue", "termsAccepted"),
                    fields(SolicitationRules.confirmation(Confirmation.EMPTY, TODAY)));
        }
    }

    @Nested
    class Submit {

        @Test
        void should_Submit_When_DraftIsComplete() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            assertEquals(SolicitationStatus.SUBMITTED, s.getStatus());
            assertEquals(NOW, s.getSubmittedAt());
            assertTrue(s.pendingIssues(TODAY).isEmpty());
        }

        @Test
        void should_RejectSubmitWithEveryPendingStep_When_DraftIsIncomplete() {
            Solicitation s = Fixtures.draft(CLIENT);
            BusinessException ex = assertThrows(BusinessException.class, () -> s.submit(TODAY, NOW));

            assertEquals(ErrorCode.SUBMISSION_INCOMPLETE, ex.getError());
            assertEquals(List.of(2, 3), steps(ex.getIssues()));
            assertTrue(ex.getMessage().contains("2, 3"));
            assertEquals(SolicitationStatus.DRAFT, s.getStatus());
        }

        @Test
        void should_RejectSubmit_When_PreferredDateHasPassedSinceTheDraft() {
            Solicitation s = Fixtures.completeDraft(CLIENT, ADDRESS_SP);
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> s.submit(TODAY.plusDays(10), NOW));
            assertEquals(List.of("preferredDate"), fields(ex.getIssues()));
        }

        @Test
        void should_RejectEditAndResubmit_When_AlreadySubmitted() {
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
        void should_RecordReviewerAndDecision_When_ReviewIsStartedAndDecided() {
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
        void should_AllowDecision_When_StatusIsSubmittedWithoutStart() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            s.decide(Decision.REJECT, "Fora do escopo atendido.", ANALYST, false, NOW);
            assertEquals(SolicitationStatus.REJECTED, s.getStatus());
            assertNull(s.getReview().startedAt());
        }

        @Test
        void should_RejectDecision_When_SolicitationIsDraft() {
            Solicitation s = Fixtures.completeDraft(CLIENT, ADDRESS_SP);
            assertEquals(ErrorCode.INVALID_STATUS_TRANSITION, assertThrows(BusinessException.class,
                    () -> s.decide(Decision.APPROVE, "Comentário válido.", ANALYST, false, NOW)).getError());
        }

        @Test
        void should_RejectChanges_When_StatusIsFinal() {
            Solicitation s = Fixtures.submitted(CLIENT, ADDRESS_SP);
            s.decide(Decision.APPROVE, "Aprovado sem ressalvas.", ANALYST, false, NOW);
            assertTrue(s.getStatus().isFinal());
            assertEquals(ErrorCode.INVALID_STATUS_TRANSITION,
                    assertThrows(BusinessException.class, () -> s.startReview(ANALYST, NOW)).getError());
        }

        @Test
        void should_DenyOtherAnalystButAllowAdmin_When_ReviewIsInProgress() {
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
