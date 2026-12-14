package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.UUID;

final class AggregationSupport {
    private AggregationSupport() {
    }

    static AggregatedResult result(SearchQuery query, List<TravelOffer> offers, long startedAtNanos) {
        long executionTimeMs = (System.nanoTime() - startedAtNanos) / 1_000_000;
        String traceId = "TRACE-FLIGHT-" + UUID.randomUUID();
        return new AggregatedResult(traceId, query, offers, executionTimeMs);
    }
}
