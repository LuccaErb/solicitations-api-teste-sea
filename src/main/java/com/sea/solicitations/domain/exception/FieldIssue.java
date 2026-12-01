package com.sea.solicitations.domain.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FieldIssue(String field, String message, Integer step) {

    public static FieldIssue of(String field, String message) {
        return new FieldIssue(field, message, null);
    }
}
