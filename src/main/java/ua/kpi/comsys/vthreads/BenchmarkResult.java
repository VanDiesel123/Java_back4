package ua.kpi.comsys.vthreads;

record BenchmarkResult(
        int requestCount,
        long totalTimeMs,
        double throughputOpsPerSecond,
        long p50LatencyMs,
        long p95LatencyMs,
        long p99LatencyMs,
        int peakThreadCount,
        long heapUsageMb
) {
}
