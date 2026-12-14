package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AggregatorTest {
    private final SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(1));

    @Test
    void threadPoolAggregatesSuccessfulProvidersAndIgnoresFailedProvider() {
        try (ThreadPoolFlightHotelAggregator aggregator =
                     new ThreadPoolFlightHotelAggregator(testProviders(), 3)) {
            verifyAggregator(aggregator);
        }
    }

    @Test
    void completableFutureAggregatesSuccessfulProvidersAndIgnoresFailedProvider() {
        verifyAggregator(new CompletableFutureFlightHotelAggregator(testProviders()));
    }

    @Test
    void virtualThreadsAggregateSuccessfulProvidersAndIgnoreFailedProvider() {
        try (VirtualThreadFlightHotelAggregator aggregator =
                     new VirtualThreadFlightHotelAggregator(testProviders())) {
            verifyAggregator(aggregator);
        }
    }

    private void verifyAggregator(FlightHotelAggregator aggregator) {
        AggregatedResult result = aggregator.aggregateOffers(query);

        assertTrue(result.traceId().startsWith("TRACE-FLIGHT-"));
        assertSame(query, result.query());
        assertEquals(2, result.offers().size());
        assertTrue(result.executionTimeMs() >= 0);
    }

    private List<TravelProvider> testProviders() {
        TravelProvider first = ignored -> List.of(offer("SkyScanner", "100.00"));
        TravelProvider second = ignored -> List.of(offer("Booking", "120.00"));
        TravelProvider failing = ignored -> {
            throw new RuntimeException("Provider timeout");
        };

        return List.of(first, second, failing);
    }

    private TravelOffer offer(String provider, String price) {
        return new TravelOffer(provider, new BigDecimal(price), 4.5, "test");
    }
}
