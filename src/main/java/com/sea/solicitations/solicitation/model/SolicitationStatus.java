package com.sea.solicitations.solicitation.model;

/**
 * Máquina de estados: DRAFT → SUBMITTED → IN_REVIEW → APPROVED / REJECTED.
 * IN_REVIEW é opcional (recomendado): o analista pode decidir direto de SUBMITTED.
 */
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
