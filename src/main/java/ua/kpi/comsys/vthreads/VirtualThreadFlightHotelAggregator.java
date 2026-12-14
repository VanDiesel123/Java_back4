package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class VirtualThreadFlightHotelAggregator implements FlightHotelAggregator, AutoCloseable {
    private final List<TravelProvider> providers;
    private final ExecutorService executor;

    public VirtualThreadFlightHotelAggregator() {
        this(ProviderFactory.defaultProviders());
    }

    VirtualThreadFlightHotelAggregator(List<TravelProvider> providers) {
        this.providers = List.copyOf(providers);
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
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
        executor.close();
    }
}
