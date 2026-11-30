package com.sea.solicitations.shared.error;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Formato único de erro da API: validação, regra de negócio, segurança e 500 saem assim. */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldIssue> errors) {

    public static ApiError of(ErrorCode code, String message, String path, List<FieldIssue> errors) {
        return new ApiError(Instant.now(), code.status().value(), code.status().getReasonPhrase(),
                code.name(), message, path, errors);
    }
}
