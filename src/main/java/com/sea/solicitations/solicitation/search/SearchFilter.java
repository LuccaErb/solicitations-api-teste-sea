package com.sea.solicitations.solicitation.search;

import java.time.LocalDate;

import com.sea.solicitations.shared.BrazilianStates;
import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.error.ErrorCode;
import com.sea.solicitations.solicitation.model.Priority;
import com.sea.solicitations.solicitation.model.ServiceType;
import com.sea.solicitations.solicitation.model.SolicitationStatus;

/**
 * Filtros pedidos na busca, já validados: a UF sai normalizada (maiúsculas) e o período não pode
 * estar invertido. {@code dateFrom}/{@code dateTo} filtram a data de criação (inclusive).
 */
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
