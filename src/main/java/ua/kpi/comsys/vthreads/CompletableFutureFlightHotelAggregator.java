package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class CompletableFutureFlightHotelAggregator implements FlightHotelAggregator {
    private final List<TravelProvider> providers;

    public CompletableFutureFlightHotelAggregator() {
        this(ProviderFactory.defaultProviders());
    }

    CompletableFutureFlightHotelAggregator(List<TravelProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        SearchQueryValidator.validate(query);
        long startedAt = System.nanoTime();

        List<CompletableFuture<List<TravelOffer>>> futures = providers.stream()
                .map(provider -> CompletableFuture
                        .supplyAsync(() -> provider.search(query))
                        .exceptionally(ignored -> List.of()))
                .toList();

        CompletableFuture<Void> allProviders = CompletableFuture.allOf(
                futures.toArray(CompletableFuture[]::new)
        );

        List<TravelOffer> offers = allProviders
                .thenApply(ignored -> futures.stream()
                        .flatMap(future -> future.join().stream())
                        .toList())
                .join();

        return AggregationSupport.result(query, offers, startedAt);
    }
}
