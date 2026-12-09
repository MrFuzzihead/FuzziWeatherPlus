package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Arrays;

/**
 * Lightweight server-tick timing harness for the game-test suite.
 *
 * <p>
 * This is intentionally not a microbenchmark. It records real dedicated-server tick durations while the
 * suite's stress probes are ticking, so a change that makes weather context push/pop or the global
 * projection path catastrophically expensive fails the normal {@code gameTestServer} run. Percentiles are
 * reported even when the loose budget passes, which makes CI logs useful for spotting trends.
 * </p>
 */
public final class PerfProbe {

    private static final int MAX_SAMPLES = 20000;
    private static final long[] DURATIONS = new long[MAX_SAMPLES];
    private static int count;
    private static long tickStartNanos;
    private static boolean recording;

    private PerfProbe() {}

    public static synchronized void begin() {
        count = 0;
        tickStartNanos = 0L;
        recording = true;
    }

    public static synchronized void onTickStart() {
        if (recording) tickStartNanos = System.nanoTime();
    }

    public static synchronized void onTickEnd() {
        if (!recording || tickStartNanos == 0L) return;
        if (count < MAX_SAMPLES) DURATIONS[count++] = System.nanoTime() - tickStartNanos;
        tickStartNanos = 0L;
    }

    public static synchronized Result finish() {
        recording = false;
        int samples = count;
        if (samples == 0) return new Result(0, 0.0D, 0.0D, 0.0D, 0.0D);

        long[] sorted = Arrays.copyOf(DURATIONS, samples);
        Arrays.sort(sorted);
        long total = 0L;
        for (int i = 0; i < samples; i++) total += sorted[i];
        return new Result(
            samples,
            sorted[samples / 2] / 1_000_000.0D,
            sorted[(int) Math.ceil(samples * 0.95D) - 1] / 1_000_000.0D,
            sorted[samples - 1] / 1_000_000.0D,
            total / (double) samples / 1_000_000.0D);
    }

    public static final class Result {

        public final int samples;
        public final double p50Ms;
        public final double p95Ms;
        public final double maxMs;
        public final double avgMs;

        Result(int samples, double p50Ms, double p95Ms, double maxMs, double avgMs) {
            this.samples = samples;
            this.p50Ms = p50Ms;
            this.p95Ms = p95Ms;
            this.maxMs = maxMs;
            this.avgMs = avgMs;
        }
    }
}
