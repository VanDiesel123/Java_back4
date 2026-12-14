package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class ThreadPoolFlightHotelAggregator implements FlightHotelAggregator, AutoCloseable {
    private static final int DEFAULT_POOL_SIZE = 10;

    private final List<TravelProvider> providers;
    private final ThreadPoolExecutor executor;

    public ThreadPoolFlightHotelAggregator() {
        this(ProviderFactory.defaultProviders(), DEFAULT_POOL_SIZE);
    }

    ThreadPoolFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        this.providers = List.copyOf(providers);
        this.executor = new ThreadPoolExecutor(
                poolSize,
                poolSize,
                0L,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>()
        );
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        SearchQueryValidator.validate(query);
        long startedAt = System.nanoTime();

        List<Future<List<TravelOffer>>> futures = providers.stream()
                .map(provider -> executor.submit(() -> provider.search(query)))
                .toList();

        List<TravelOffer> offers = new ArrayList<>();
        for (Future<List<TravelOffer>> future : futures) {
            try {
                offers.addAll(future.get());
            } catch (ExecutionException ignored) {
                // Provider failure is intentionally ignored according to the task.
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Aggregation interrupted", e);
            }
        }

        return AggregationSupport.result(query, offers, startedAt);
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }
}
