package com.sea.solicitations.shared.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Problema pontual em um campo. {@code step} é preenchido quando o problema pertence a uma
 * etapa da solicitação (1 = dados básicos, 2 = endereço, 3 = confirmação).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FieldIssue(String field, String message, Integer step) {

    public static FieldIssue of(String field, String message) {
        return new FieldIssue(field, message, null);
    }
}
