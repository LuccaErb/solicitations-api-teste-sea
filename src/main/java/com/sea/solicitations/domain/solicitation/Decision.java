package com.sea.solicitations.domain.solicitation;

public enum Decision {
    APPROVE(SolicitationStatus.APPROVED),
    REJECT(SolicitationStatus.REJECTED);

    private final SolicitationStatus resultingStatus;

    Decision(SolicitationStatus resultingStatus) {
        this.resultingStatus = resultingStatus;
    }

    public SolicitationStatus resultingStatus() {
        return resultingStatus;
    }
}
