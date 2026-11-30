package com.sea.solicitations.solicitation.web.dto.request;

import com.sea.solicitations.solicitation.model.Decision;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @NotNull Decision decision,
        @NotBlank @Size(min = 10, max = 1000, message = "deve ter entre 10 e 1000 caracteres") String comment) {

    public DecisionRequest {
        comment = comment == null ? null : comment.strip();
    }
}
