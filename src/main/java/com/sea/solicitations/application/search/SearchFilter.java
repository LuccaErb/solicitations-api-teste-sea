package com.sea.solicitations.application.search;

import java.time.LocalDate;

import com.sea.solicitations.domain.BrazilianStates;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.solicitation.Priority;
import com.sea.solicitations.domain.solicitation.ServiceType;
import com.sea.solicitations.domain.solicitation.SolicitationStatus;

public record SearchFilter(
        String text,
        SolicitationStatus status,
        ServiceType serviceType,
        Priority priority,
        String state,
        LocalDate dateFrom,
        LocalDate dateTo) {

    public SearchFilter {
        text = text == null || text.isBlank() ? null : text.trim();
        state = normalizeState(state);
        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            throw new BusinessException(ErrorCode.INVALID_DATE_RANGE);
        }
    }

    public boolean hasText() {
        return text != null;
    }

    private static String normalizeState(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String state = BrazilianStates.normalize(raw);
        if (state == null) {
            throw new BusinessException(ErrorCode.INVALID_UF, raw);
        }
        return state;
    }
}
