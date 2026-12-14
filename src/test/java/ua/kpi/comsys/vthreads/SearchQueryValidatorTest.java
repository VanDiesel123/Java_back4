package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SearchQueryValidatorTest {

    @Test
    void acceptsValidQuery() {
        SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(1));
        assertDoesNotThrow(() -> SearchQueryValidator.validate(query));
    }

    @Test
    void rejectsInvalidOrigin() {
        SearchQuery query = new SearchQuery("kbp", "LHR", LocalDate.now().plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> SearchQueryValidator.validate(query));
    }

    @Test
    void rejectsSameOriginAndDestination() {
        SearchQuery query = new SearchQuery("KBP", "KBP", LocalDate.now().plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> SearchQueryValidator.validate(query));
    }

    @Test
    void rejectsPastDate() {
        SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().minusDays(1));
        assertThrows(IllegalArgumentException.class, () -> SearchQueryValidator.validate(query));
    }

    @Test
    void rejectsDateMoreThanOneYearAhead() {
        SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().plusYears(1).plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> SearchQueryValidator.validate(query));
    }
}
