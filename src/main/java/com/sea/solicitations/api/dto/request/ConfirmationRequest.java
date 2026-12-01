package com.sea.solicitations.api.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.sea.solicitations.domain.solicitation.Confirmation;
import com.sea.solicitations.domain.solicitation.Priority;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

public record ConfirmationRequest(
        Priority priority,
        LocalDate preferredDate,
        @DecimalMin(value = "0.00", message = "deve ser maior ou igual a 0")
        @Digits(integer = 13, fraction = 2, message = "deve ter no máximo 2 casas decimais") BigDecimal estimatedValue,
        Boolean termsAccepted) {

    public Confirmation toDomain() {
        return new Confirmation(priority, preferredDate, estimatedValue, Boolean.TRUE.equals(termsAccepted));
    }
}
