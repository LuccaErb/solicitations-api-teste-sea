package com.sea.solicitations.solicitation.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.sea.solicitations.solicitation.model.Priority;
import com.sea.solicitations.solicitation.model.ServiceType;
import com.sea.solicitations.solicitation.model.SolicitationStatus;

/** Item de resultado da busca (modelo de leitura vindo do índice). {@code score} só existe em buscas por relevância. */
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
