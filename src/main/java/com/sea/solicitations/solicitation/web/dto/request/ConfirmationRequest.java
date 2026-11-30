package com.sea.solicitations.solicitation.web.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.sea.solicitations.solicitation.model.Confirmation;
import com.sea.solicitations.solicitation.model.Priority;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/**
 * Etapa 3. Regras cruzadas (HIGH ⇒ valor ≥ 100, data não pode estar no passado, termos aceitos)
 * ficam no domínio e aparecem como pendências.
 */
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
