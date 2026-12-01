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
        @DecimalMin(value = "0.00", message = "must be greater than or equal to 0")
        @Digits(integer = 13, fraction = 2, message = "must have at most 2 decimal places") BigDecimal estimatedValue,
        Boolean termsAccepted) {

    public Confirmation toDomain() {
        return new Confirmation(priority, preferredDate, estimatedValue, Boolean.TRUE.equals(termsAccepted));
    }
}
