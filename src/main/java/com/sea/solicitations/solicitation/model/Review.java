package com.sea.solicitations.solicitation.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Análise da solicitação: quem pegou, quando e o que decidiu. Imutável: cada passo devolve um
 * novo {@code Review}, e quem troca o status é a {@link Solicitation}.
 */
@Embeddable
public record Review(
        @Column(name = "reviewer_id") UUID reviewerId,
        @Column(name = "review_started_at") Instant startedAt,
        @Column(name = "decision_comment", length = 1000) String comment,
        @Column(name = "decided_at") Instant decidedAt) {

    public static final Review NONE = new Review(null, null, null, null);

    public boolean exists() {
        return reviewerId != null;
    }

    public boolean isAssignedToSomeoneOtherThan(UUID userId) {
        return reviewerId != null && !reviewerId.equals(userId);
    }

    Review start(UUID analystId, Instant now) {
        return new Review(Objects.requireNonNull(analystId, "analystId"), now, null, null);
    }

    Review decided(UUID deciderId, String decisionComment, Instant now) {
        return new Review(deciderId, startedAt, decisionComment, now);
    }
}
