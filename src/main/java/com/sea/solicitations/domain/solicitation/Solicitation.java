package com.sea.solicitations.domain.solicitation;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import lombok.Getter;
import lombok.NoArgsConstructor;

import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.exception.FieldIssue;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "solicitations")
@Getter
@NoArgsConstructor
public class Solicitation {

    @Id
    private UUID id;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SolicitationStatus status;

    @Column(name = "current_step", nullable = false)
    private int currentStep;

    @Embedded
    private BasicData basicData;

    @Embedded
    private Address address;

    @Embedded
    private Confirmation confirmation;

    @Embedded
    private Review review;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public static Solicitation newDraft(UUID clientId, BasicData basicData, LocalDate today, Instant now) {
        Solicitation s = new Solicitation();
        s.id = UUID.randomUUID();
        s.clientId = Objects.requireNonNull(clientId, "clientId");
        s.status = SolicitationStatus.DRAFT;
        s.currentStep = SolicitationRules.STEP_BASIC_DATA;
        s.address = Address.EMPTY;
        s.confirmation = Confirmation.EMPTY;
        s.review = Review.NONE;
        s.createdAt = now;
        s.updateBasicData(basicData, today, now);
        return s;
    }

    public void updateBasicData(BasicData data, LocalDate today, Instant now) {
        assertCanEditStep(SolicitationRules.STEP_BASIC_DATA);
        this.basicData = data;
        recalculateStep(today, now);
    }

    public void updateAddress(Address data, LocalDate today, Instant now) {
        assertCanEditStep(SolicitationRules.STEP_ADDRESS);
        this.address = data;
        recalculateStep(today, now);
    }

    public void updateConfirmation(Confirmation data, LocalDate today, Instant now) {
        assertCanEditStep(SolicitationRules.STEP_CONFIRMATION);
        this.confirmation = data;
        recalculateStep(today, now);
    }

    public void assertCanEditStep(int step) {
        assertDraft();
        if (step > currentStep) {
            throw new BusinessException(ErrorCode.STEP_LOCKED, currentStep, step);
        }
    }

    public List<FieldIssue> pendingIssues(LocalDate today) {
        return status == SolicitationStatus.DRAFT ? SolicitationRules.validate(this, today) : List.of();
    }

    public void submit(LocalDate today, Instant now) {
        assertDraft();
        SolicitationRules.assertComplete(this, today);
        transitionTo(SolicitationStatus.SUBMITTED);
        this.submittedAt = now;
        this.updatedAt = now;
    }

    public void startReview(UUID analystId, Instant now) {
        transitionTo(SolicitationStatus.IN_REVIEW);
        this.review = getReview().start(analystId, now);
        this.updatedAt = now;
    }

    public void decide(Decision decision, String comment, UUID deciderId, boolean override, Instant now) {
        if (!override && status == SolicitationStatus.IN_REVIEW && getReview().isAssignedToSomeoneOtherThan(deciderId)) {
            throw new BusinessException(ErrorCode.REVIEW_ASSIGNED_TO_ANOTHER_ANALYST);
        }
        transitionTo(Objects.requireNonNull(decision, "decision").resultingStatus());
        this.review = getReview().decided(deciderId, comment, now);
        this.updatedAt = now;
    }

    public boolean isOwnedBy(UUID userId) {
        return clientId.equals(userId);
    }

    private void assertDraft() {
        if (status != SolicitationStatus.DRAFT) {
            throw new BusinessException(ErrorCode.SOLICITATION_NOT_EDITABLE, status);
        }
    }

    private void transitionTo(SolicitationStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION, status, target);
        }
        this.status = target;
    }

    private void recalculateStep(LocalDate today, Instant now) {
        this.currentStep = SolicitationRules.firstIncompleteStep(this, today);
        this.updatedAt = now;
    }

    public BasicData getBasicData() {
        return basicData == null ? BasicData.EMPTY : basicData;
    }

    public Address getAddress() {
        return address == null ? Address.EMPTY : address;
    }

    public Confirmation getConfirmation() {
        return confirmation == null ? Confirmation.EMPTY : confirmation;
    }

    public Review getReview() {
        return review == null ? Review.NONE : review;
    }
}
