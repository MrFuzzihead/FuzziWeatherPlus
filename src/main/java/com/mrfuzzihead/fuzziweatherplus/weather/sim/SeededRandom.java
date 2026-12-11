package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Small deterministic SplitMix64 stream. The simulation never uses {@link java.util.Random} or
 * {@link Math#random()}, so a world seed plus storm id reproduces the same storm.
 */
public final class SeededRandom {

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    private long state;

    public SeededRandom(long seed) {
        reset(seed);
    }

    public void reset(long seed) {
        this.state = seed;
    }

    public long state() {
        return state;
    }

    public long nextLong() {
        state += GOLDEN_GAMMA;
        long z = state;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53D;
    }

    public double nextDouble(double minInclusive, double maxExclusive) {
        return minInclusive + nextDouble() * (maxExclusive - minInclusive);
    }

    public int nextInt(int bound) {
        if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
        int bits;
        int value;
        do {
            bits = (int) (nextLong() >>> 33);
            value = bits % bound;
        } while (bits - value + (bound - 1) < 0);
        return value;
    }

    /** Deterministically mixes a seed with a storm id or other integer key. */
    public static long mix(long seed, long value) {
        SeededRandom random = new SeededRandom(seed ^ (value * GOLDEN_GAMMA));
        return random.nextLong();
    }
}
