package com.sea.solicitations.application.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;

class SearchSortTest {

    @Test
    void should_SortByRelevanceOrNewest_When_SortIsNotInformed() {
        assertEquals(SearchSort.NEWEST_FIRST, SearchSort.parse(null, false));
        assertEquals(SearchSort.RELEVANCE, SearchSort.parse(" ", true));
    }

    @Test
    void should_ParseFieldAndDirection_When_SortIsValid() {
        assertEquals(new SearchSort(SearchSort.Field.PRIORITY, true), SearchSort.parse("priority,ASC", false));
        assertEquals(new SearchSort(SearchSort.Field.TITLE, false), SearchSort.parse("title", true));
    }

    @Test
    void should_RejectSort_When_FieldOrDirectionIsUnknown() {
        BusinessException field = assertThrows(BusinessException.class, () -> SearchSort.parse("password", false));
        assertEquals(ErrorCode.INVALID_SORT_FIELD, field.getError());
        assertTrue(field.getMessage().contains("createdAt"));
        assertEquals(ErrorCode.INVALID_SORT_DIRECTION,
                assertThrows(BusinessException.class, () -> SearchSort.parse("createdAt,up", false)).getError());
    }
}
