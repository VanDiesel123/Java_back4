package ua.kpi.comsys.vthreads;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class PerformanceBenchmarkMain {
    private static final int DEFAULT_WARM_UP_REQUESTS = 1_000;
    private static final int DEFAULT_BENCHMARK_REQUESTS = 10_000;

    private PerformanceBenchmarkMain() {
    }

    public static void main(String[] args) {
        BenchmarkConfig config = BenchmarkConfig.fromArgs(args);

        System.out.printf("Warm-up requests: %d%n", config.warmUpRequests());
        System.out.printf("Benchmark requests: %d%n%n", config.benchmarkRequests());

        try (ThreadPoolFlightHotelAggregator threadPool = new ThreadPoolFlightHotelAggregator()) {
            runApproach("ThreadPoolExecutor", threadPool, config);
        }

        runApproach("CompletableFuture", new CompletableFutureFlightHotelAggregator(), config);

        try (VirtualThreadFlightHotelAggregator virtualThreads = new VirtualThreadFlightHotelAggregator()) {
            runApproach("VirtualThreads", virtualThreads, config);
        }
    }

    private static void runApproach(
            String name,
            FlightHotelAggregator aggregator,
            BenchmarkConfig config
    ) {
        System.out.println("=== " + name + " ===");
        System.out.println("Warm-up phase...");
        executeRequests(aggregator, config.warmUpRequests(), false);

        System.gc();
        sleepQuietly(250);

        System.out.println("Execution phase...");
        BenchmarkResult result = executeRequests(aggregator, config.benchmarkRequests(), true);
        printResult(result, name);
        System.out.println();
    }

    private static BenchmarkResult executeRequests(
            FlightHotelAggregator aggregator,
            int requestCount,
            boolean collectMetrics
    ) {
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        if (collectMetrics) {
            threadBean.resetPeakThreadCount();
        }

        List<Long> latencies = collectMetrics
                ? Collections.synchronizedList(new ArrayList<>(requestCount))
                : null;

        long benchmarkStartedAt = System.nanoTime();

        // The benchmark driver uses virtual threads so that the driver itself does not
        // become the bottleneck. The compared business implementation still determines
        // how its three provider calls are executed.
        try (ExecutorService requestExecutor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> requests = new ArrayList<>(requestCount);

            for (int i = 0; i < requestCount; i++) {
                int requestNumber = i;
                requests.add(requestExecutor.submit(() -> {
                    SearchQuery query = createQuery(requestNumber);
                    long requestStartedAt = System.nanoTime();
                    aggregator.aggregateOffers(query);

                    if (collectMetrics) {
                        long latencyMs = (System.nanoTime() - requestStartedAt) / 1_000_000;
                        latencies.add(latencyMs);
                    }
                }));
            }

            waitForAll(requests);
        }

        long totalTimeMs = (System.nanoTime() - benchmarkStartedAt) / 1_000_000;

        if (!collectMetrics) {
            return null;
        }

        List<Long> sortedLatencies = new ArrayList<>(latencies);
        Collections.sort(sortedLatencies);

        double seconds = Math.max(totalTimeMs / 1_000.0, 0.001);
        double throughput = requestCount / seconds;

        return new BenchmarkResult(
                requestCount,
                totalTimeMs,
                throughput,
                percentile(sortedLatencies, 0.50),
                percentile(sortedLatencies, 0.95),
                percentile(sortedLatencies, 0.99),
                threadBean.getPeakThreadCount(),
                usedHeapMb()
        );
    }

    private static SearchQuery createQuery(int requestNumber) {
        String destination = switch (requestNumber % 4) {
            case 0 -> "LHR";
            case 1 -> "JFK";
            case 2 -> "CDG";
            default -> "FRA";
        };

        return new SearchQuery("KBP", destination, LocalDate.now().plusMonths(1));
    }

    private static void waitForAll(List<Future<?>> requests) {
        for (Future<?> request : requests) {
            try {
                request.get();
            } catch (ExecutionException e) {
                throw new IllegalStateException("Benchmark request failed", e.getCause());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Benchmark interrupted", e);
            }
        }
    }

    private static long percentile(List<Long> sortedValues, double percentile) {
        if (sortedValues.isEmpty()) {
            return 0;
        }

        int index = (int) Math.ceil(percentile * sortedValues.size()) - 1;
        index = Math.max(0, Math.min(index, sortedValues.size() - 1));
        return sortedValues.get(index);
    }

    private static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }

    private static void printResult(BenchmarkResult result, String approach) {
        System.out.printf("Approach: %s%n", approach);
        System.out.printf("Requests: %d%n", result.requestCount());
        System.out.printf("Total time: %d ms%n", result.totalTimeMs());
        System.out.printf("Throughput: %.2f ops/sec%n", result.throughputOpsPerSecond());
        System.out.printf("p50 latency: %d ms%n", result.p50LatencyMs());
        System.out.printf("p95 latency: %d ms%n", result.p95LatencyMs());
        System.out.printf("p99 latency: %d ms%n", result.p99LatencyMs());
        System.out.printf("Peak thread count: %d%n", result.peakThreadCount());
        System.out.printf("Heap usage: %d MB%n", result.heapUsageMb());
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private record BenchmarkConfig(int warmUpRequests, int benchmarkRequests) {
        static BenchmarkConfig fromArgs(String[] args) {
            int warmUp = DEFAULT_WARM_UP_REQUESTS;
            int requests = DEFAULT_BENCHMARK_REQUESTS;

            for (String arg : args) {
                if (arg.startsWith("--warmup=")) {
                    warmUp = positiveInt(arg.substring("--warmup=".length()), "warmup");
                } else if (arg.startsWith("--requests=")) {
                    requests = positiveInt(arg.substring("--requests=".length()), "requests");
                }
            }

            return new BenchmarkConfig(warmUp, requests);
        }

        private static int positiveInt(String value, String name) {
            try {
                int parsed = Integer.parseInt(value);
                if (parsed <= 0) {
                    throw new IllegalArgumentException(name + " must be greater than 0");
                }
                return parsed;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(name + " must be a positive integer", e);
            }
        }
    }
}
