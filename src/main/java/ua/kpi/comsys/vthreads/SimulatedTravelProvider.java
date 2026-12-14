package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class SimulatedTravelProvider implements TravelProvider {
    private static final double FAILURE_PROBABILITY = 0.15;
    private static final long MIN_DELAY_MS = 200;
    private static final long MAX_DELAY_MS = 800;

    private final String providerName;

    public SimulatedTravelProvider(String providerName) {
        if (providerName == null || providerName.isBlank()) {
            throw new IllegalArgumentException("providerName cannot be null or blank");
        }
        this.providerName = providerName;
    }

    @Override
    public List<TravelOffer> search(SearchQuery query) {
        simulateBlockingIo();

        if (ThreadLocalRandom.current().nextDouble() < FAILURE_PROBABILITY) {
            throw new RuntimeException("Provider timeout");
        }

        return List.of(
                createOffer(query, "Standard"),
                createOffer(query, "Flexible")
        );
    }

    private void simulateBlockingIo() {
        long delay = ThreadLocalRandom.current().nextLong(MIN_DELAY_MS, MAX_DELAY_MS + 1);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Provider request interrupted", e);
        }
    }

    private TravelOffer createOffer(SearchQuery query, String tariff) {
        ThreadLocalRandom random = ThreadLocalRandom.current();

        long cents = random.nextLong(5_000, 250_001);
        BigDecimal price = BigDecimal.valueOf(cents, 2);
        double rating = BigDecimal.valueOf(random.nextDouble(1.0, 5.0001))
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();

        String details = "%s offer %s -> %s on %s"
                .formatted(tariff, query.origin(), query.destination(), query.date());

        return new TravelOffer(providerName, price, rating, details);
    }
}
