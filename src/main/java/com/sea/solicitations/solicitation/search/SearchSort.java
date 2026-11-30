package com.sea.solicitations.solicitation.search;

import com.sea.solicitations.shared.error.ErrorCode;
import java.util.Arrays;
import java.util.stream.Collectors;

import com.sea.solicitations.shared.error.BusinessException;

/**
 * Ordenação permitida na busca (allowlist). Formato aceito: {@code campo,direcao}, ex.: {@code createdAt,desc}.
 * Sem sort: relevância quando há texto livre, senão mais recentes primeiro.
 */
public record SearchSort(Field field, boolean ascending) {

    public enum Field {
        RELEVANCE(null),
        CREATED_AT("createdAt"),
        SUBMITTED_AT("submittedAt"),
        UPDATED_AT("updatedAt"),
        PRIORITY("priority"),
        ESTIMATED_VALUE("estimatedValue"),
        PREFERRED_DATE("preferredDate"),
        TITLE("title");

        private final String apiName;

        Field(String apiName) {
            this.apiName = apiName;
        }
    }

    public static final SearchSort RELEVANCE = new SearchSort(Field.RELEVANCE, false);
    public static final SearchSort NEWEST_FIRST = new SearchSort(Field.CREATED_AT, false);

    public static SearchSort parse(String raw, boolean hasText) {
        if (raw == null || raw.isBlank()) {
            return hasText ? RELEVANCE : NEWEST_FIRST;
        }
        String[] parts = raw.split(",");
        String name = parts[0].trim();
        Field field = Arrays.stream(Field.values())
                .filter(f -> name.equals(f.apiName))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_SORT_FIELD, allowedFields()));
        boolean ascending = false;
        if (parts.length > 1) {
            String direction = parts[1].trim();
            if (!direction.equalsIgnoreCase("asc") && !direction.equalsIgnoreCase("desc")) {
                throw new BusinessException(ErrorCode.INVALID_SORT_DIRECTION);
            }
            ascending = direction.equalsIgnoreCase("asc");
        }
        return new SearchSort(field, ascending);
    }

    private static String allowedFields() {
        return Arrays.stream(Field.values())
                .filter(f -> f.apiName != null)
                .map(f -> f.apiName)
                .collect(Collectors.joining(", "));
    }
}
