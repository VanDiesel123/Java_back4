package ua.kpi.comsys.vthreads;

import java.util.List;

final class ProviderFactory {
    private ProviderFactory() {
    }

    static List<TravelProvider> defaultProviders() {
        return List.of(
                new SimulatedTravelProvider("SkyScanner"),
                new SimulatedTravelProvider("Booking"),
                new SimulatedTravelProvider("Expedia")
        );
    }
}
