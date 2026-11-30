package com.sea.solicitations.solicitation.search;

import com.sea.solicitations.shared.error.ErrorCode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sea.solicitations.shared.error.BusinessException;

class SearchSortTest {

    @Test
    void defaultsToRelevanceWithTextAndNewestFirstWithout() {
        assertEquals(SearchSort.NEWEST_FIRST, SearchSort.parse(null, false));
        assertEquals(SearchSort.RELEVANCE, SearchSort.parse(" ", true));
    }

    @Test
    void parsesFieldAndDirection() {
        assertEquals(new SearchSort(SearchSort.Field.PRIORITY, true), SearchSort.parse("priority,ASC", false));
        assertEquals(new SearchSort(SearchSort.Field.TITLE, false), SearchSort.parse("title", true));
    }

    @Test
    void rejectsUnknownFieldsAndDirections() {
        BusinessException field = assertThrows(BusinessException.class, () -> SearchSort.parse("password", false));
        assertEquals(ErrorCode.INVALID_SORT_FIELD, field.getError());
        assertTrue(field.getMessage().contains("createdAt"));
        assertEquals(ErrorCode.INVALID_SORT_DIRECTION,
                assertThrows(BusinessException.class, () -> SearchSort.parse("createdAt,up", false)).getError());
    }
}
