package com.sea.solicitations.solicitation.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.error.ErrorCode;

class SearchFilterTest {

    static SearchFilter filter(String text, String state, LocalDate from, LocalDate to) {
        return new SearchFilter(text, null, null, null, state, from, to);
    }

    @Test
    void normalizesStateAndText() {
        SearchFilter f = filter("  rede  ", " sp ", null, null);
        assertEquals("SP", f.state());
        assertEquals("rede", f.text());
        assertTrue(f.hasText());
    }

    @Test
    void blankTextAndStateMeanNoFilter() {
        SearchFilter f = filter("   ", " ", null, null);
        assertNull(f.state());
        assertFalse(f.hasText());
    }

    @Test
    void rejectsUnknownStateAndInvertedPeriod() {
        assertEquals(ErrorCode.INVALID_UF,
                assertThrows(BusinessException.class, () -> filter(null, "XX", null, null)).getError());
        LocalDate today = LocalDate.of(2026, 11, 28);
        assertEquals(ErrorCode.INVALID_DATE_RANGE, assertThrows(BusinessException.class,
                () -> filter(null, null, today, today.minusDays(1))).getError());
    }
}
