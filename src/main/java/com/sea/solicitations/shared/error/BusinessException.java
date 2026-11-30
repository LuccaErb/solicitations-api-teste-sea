package com.sea.solicitations.shared.error;

import java.util.List;

/**
 * Única exceção de negócio da aplicação. Carrega um {@link ErrorCode} e, opcionalmente, os campos
 * com problema (ex.: todas as pendências do submit).
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode error;
    private final transient List<FieldIssue> issues;

    public BusinessException(ErrorCode error, Object... args) {
        this(error, List.of(), args);
    }

    public BusinessException(ErrorCode error, List<FieldIssue> issues, Object... args) {
        super(error.message(args));
        this.error = error;
        this.issues = List.copyOf(issues);
    }

    public ErrorCode getError() {
        return error;
    }

    public List<FieldIssue> getIssues() {
        return issues;
    }
}
