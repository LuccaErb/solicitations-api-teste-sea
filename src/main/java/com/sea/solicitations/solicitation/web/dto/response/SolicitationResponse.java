package com.sea.solicitations.solicitation.web.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.sea.solicitations.shared.error.FieldIssue;
import com.sea.solicitations.solicitation.model.Address;
import com.sea.solicitations.solicitation.model.BasicData;
import com.sea.solicitations.solicitation.model.Confirmation;
import com.sea.solicitations.solicitation.model.Priority;
import com.sea.solicitations.solicitation.model.Review;
import com.sea.solicitations.solicitation.model.ServiceType;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.model.SolicitationRules;
import com.sea.solicitations.solicitation.model.SolicitationStatus;

/**
 * Visão completa da solicitação. Em DRAFT, {@code pendingIssues} diz exatamente o que falta
 * (campo + etapa) e {@code currentStep} indica de onde continuar (4 = pronta para submit).
 */
public record SolicitationResponse(
        UUID id,
        UUID clientId,
        SolicitationStatus status,
        int currentStep,
        boolean readyToSubmit,
        BasicDataView basicData,
        AddressView address,
        ConfirmationView confirmation,
        List<FieldIssue> pendingIssues,
        ReviewView review,
        Instant createdAt,
        Instant updatedAt,
        Instant submittedAt) {

    public record BasicDataView(ServiceType serviceType, String title, String description, boolean complete) {

        static BasicDataView of(BasicData b, boolean complete) {
            return new BasicDataView(b.serviceType(), b.title(), b.description(), complete);
        }
    }

    public record AddressView(String cep, String street, String neighborhood, String city, String state,
                              String number, String complement, boolean complete) {

        static AddressView of(Address a, boolean complete) {
            return new AddressView(a.cep(), a.street(), a.neighborhood(), a.city(), a.state(), a.number(),
                    a.complement(), complete);
        }
    }

    public record ConfirmationView(Priority priority, LocalDate preferredDate, BigDecimal estimatedValue,
                                   boolean termsAccepted, boolean complete) {

        static ConfirmationView of(Confirmation c, boolean complete) {
            return new ConfirmationView(c.priority(), c.preferredDate(), c.estimatedValue(), c.termsAccepted(),
                    complete);
        }
    }

    public record ReviewView(UUID reviewerId, Instant reviewStartedAt, String decisionComment, Instant decidedAt) {

        /** {@code null} enquanto nenhum analista iniciou a análise. */
        static ReviewView of(Review r) {
            return r.exists() ? new ReviewView(r.reviewerId(), r.startedAt(), r.comment(), r.decidedAt()) : null;
        }
    }

    public static SolicitationResponse from(Solicitation s, LocalDate today) {
        List<FieldIssue> issues = s.pendingIssues(today);
        return new SolicitationResponse(
                s.getId(),
                s.getClientId(),
                s.getStatus(),
                s.getCurrentStep(),
                s.getStatus() == SolicitationStatus.DRAFT && issues.isEmpty(),
                BasicDataView.of(s.getBasicData(), isComplete(issues, SolicitationRules.STEP_BASIC_DATA)),
                AddressView.of(s.getAddress(), isComplete(issues, SolicitationRules.STEP_ADDRESS)),
                ConfirmationView.of(s.getConfirmation(), isComplete(issues, SolicitationRules.STEP_CONFIRMATION)),
                issues,
                ReviewView.of(s.getReview()),
                s.getCreatedAt(),
                s.getUpdatedAt(),
                s.getSubmittedAt());
    }

    private static boolean isComplete(List<FieldIssue> issues, int step) {
        return issues.stream().noneMatch(i -> i.step() != null && i.step() == step);
    }
}
