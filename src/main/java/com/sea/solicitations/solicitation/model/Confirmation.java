package com.sea.solicitations.solicitation.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Etapa 3. */
@Embeddable
public record Confirmation(
        @Enumerated(EnumType.STRING) @Column(name = "priority", length = 10) Priority priority,
        @Column(name = "preferred_date") LocalDate preferredDate,
        @Column(name = "estimated_value", precision = 15, scale = 2) BigDecimal estimatedValue,
        @Column(name = "terms_accepted", nullable = false) boolean termsAccepted) {

    public static final Confirmation EMPTY = new Confirmation(null, null, null, false);
}
