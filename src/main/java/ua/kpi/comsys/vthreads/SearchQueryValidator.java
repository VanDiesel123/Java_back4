package ua.kpi.comsys.vthreads;

import java.time.LocalDate;
import java.util.regex.Pattern;

final class SearchQueryValidator {
    private static final Pattern IATA_PATTERN = Pattern.compile("[A-Z]{3}");

    private SearchQueryValidator() {
    }

    static void validate(SearchQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("query cannot be null");
        }

        if (query.origin() == null || !IATA_PATTERN.matcher(query.origin()).matches()) {
            throw new IllegalArgumentException("origin must be a 3-letter uppercase IATA code");
        }

        if (query.destination() == null || !IATA_PATTERN.matcher(query.destination()).matches()) {
            throw new IllegalArgumentException("destination must be a 3-letter uppercase IATA code");
        }

        if (query.origin().equals(query.destination())) {
            throw new IllegalArgumentException("destination must be different from origin");
        }

        if (query.date() == null) {
            throw new IllegalArgumentException("date cannot be null");
        }

        LocalDate today = LocalDate.now();
        LocalDate maxDate = today.plusYears(1);

        if (query.date().isBefore(today) || query.date().isAfter(maxDate)) {
            throw new IllegalArgumentException("date must be between today and one year from today");
        }
    }
}
