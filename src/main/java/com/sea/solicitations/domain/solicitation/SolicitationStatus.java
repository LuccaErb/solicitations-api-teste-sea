package com.sea.solicitations.domain.solicitation;

public enum SolicitationStatus {
    DRAFT,
    SUBMITTED,
    IN_REVIEW,
    APPROVED,
    REJECTED;

    public boolean canTransitionTo(SolicitationStatus target) {
        return switch (this) {
            case DRAFT -> target == SUBMITTED;
            case SUBMITTED -> target == IN_REVIEW || target == APPROVED || target == REJECTED;
            case IN_REVIEW -> target == APPROVED || target == REJECTED;
            case APPROVED, REJECTED -> false;
        };
    }

    public boolean isFinal() {
        return this == APPROVED || this == REJECTED;
    }
}
