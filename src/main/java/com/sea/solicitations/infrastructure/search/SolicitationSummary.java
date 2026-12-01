package com.sea.solicitations.infrastructure.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.sea.solicitations.domain.solicitation.Priority;
import com.sea.solicitations.domain.solicitation.ServiceType;
import com.sea.solicitations.domain.solicitation.SolicitationStatus;

public record SolicitationSummary(
        UUID id,
        UUID clientId,
        SolicitationStatus status,
        ServiceType serviceType,
        Priority priority,
        String title,
        String city,
        String state,
        BigDecimal estimatedValue,
        LocalDate preferredDate,
        Instant createdAt,
        Instant submittedAt,
        Float score) {
}
