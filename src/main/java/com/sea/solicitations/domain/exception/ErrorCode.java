package com.sea.solicitations.domain.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "The request has invalid fields or parameters."),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Request body is missing, malformed or has an invalid type."),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "Invalid or missing parameter."),
    INVALID_UF(HttpStatus.BAD_REQUEST, "Invalid UF: %s."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method not supported on this route."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use Content-Type: application/json."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "The record was changed by another operation. Reload it and try again."),
    DATA_INTEGRITY_VIOLATION(HttpStatus.CONFLICT, "The operation violates a data constraint."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error. Please try again later."),

    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Missing, invalid or expired token."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid e-mail or password."),
    TOKEN_USER_NOT_FOUND(HttpStatus.UNAUTHORIZED, "The token's user no longer exists."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Your role is not allowed to access this resource."),

    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "E-mail already registered."),
    INVALID_ROLE(HttpStatus.BAD_REQUEST, "ADMIN can only create ANALYST or ADMIN users. Clients sign up at /auth/register."),
    COVERAGE_ONLY_FOR_ANALYSTS(HttpStatus.CONFLICT, "Only ANALYST users have coverage UFs."),
    INVALID_COVERAGE(HttpStatus.BAD_REQUEST, "The coverage has invalid UFs."),
    ANALYST_COVERAGE_REQUIRED(HttpStatus.BAD_REQUEST, "An ANALYST must cover at least one UF (coverageUfs)."),

    SOLICITATION_NOT_FOUND(HttpStatus.NOT_FOUND, "Solicitation not found."),
    SOLICITATION_NOT_EDITABLE(HttpStatus.CONFLICT,
            "Only DRAFT solicitations can be changed or submitted (current status: %s)."),
    STEP_LOCKED(HttpStatus.CONFLICT, "Complete step %d before filling in step %d."),
    SUBMISSION_INCOMPLETE(HttpStatus.UNPROCESSABLE_ENTITY,
            "The solicitation cannot be submitted. Steps with pending issues: %s."),
    INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT, "Invalid status transition: %s → %s."),
    REVIEW_ASSIGNED_TO_ANOTHER_ANALYST(HttpStatus.CONFLICT, "This solicitation is being reviewed by another analyst."),
    REVIEW_NOT_ALLOWED(HttpStatus.FORBIDDEN, "Only analysts and administrators can review solicitations."),
    UF_OUT_OF_COVERAGE(HttpStatus.FORBIDDEN, "UF %s is not in your coverage."),

    CEP_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, "CEP %s not found. Step 2 was not completed."),
    CEP_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE,
            "The CEP service is unavailable right now. Step 2 was not completed; please try again."),
    INVALID_DATE_RANGE(HttpStatus.BAD_REQUEST, "dateFrom cannot be after dateTo."),
    INVALID_SORT_FIELD(HttpStatus.BAD_REQUEST, "Invalid sort field. Use one of: %s."),
    INVALID_SORT_DIRECTION(HttpStatus.BAD_REQUEST, "Sort direction must be asc or desc.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message(Object... args) {
        return args.length == 0 ? message : String.format(message, args);
    }
}
