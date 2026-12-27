package com.mrfuzzihead.fuzziweatherplus.climate.domain;

/** Opt-in bounded multi-domain/world-scale chunk-aware climate domain tuning for M6.3f; disabled by default. */
public final class ClimateDomainConfig {

    public final boolean enabled;
    public final int maxDomains;
    public final int maxActiveRegions;
    public final double blendDistanceMeters;
    public final int maxChunkSamplesPerStep;

    private ClimateDomainConfig(Builder b) {
        this.enabled = b.enabled;
        this.maxDomains = clampInt(b.maxDomains, 1, 64);
        this.maxActiveRegions = clampInt(b.maxActiveRegions, 1, 128);
        this.blendDistanceMeters = clamp(finite(b.blendDistanceMeters, 256.0D), 0.0D, 4096.0D);
        this.maxChunkSamplesPerStep = clampInt(b.maxChunkSamplesPerStep, 1, 1024);
    }

    public static ClimateDomainConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double finite(double v, double f) {
        return Double.isFinite(v) ? v : f;
    }

    private static double clamp(double v, double min, double max) {
        if (!Double.isFinite(v)) return min;
        return v < min ? min : (v > max ? max : v);
    }

    private static int clampInt(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static final class Builder {

        private boolean enabled;
        private int maxDomains = 8;
        private int maxActiveRegions = 16;
        private double blendDistanceMeters = 256.0D;
        private int maxChunkSamplesPerStep = 64;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder maxDomains(int v) {
            this.maxDomains = v;
            return this;
        }

        public Builder maxActiveRegions(int v) {
            this.maxActiveRegions = v;
            return this;
        }

        public Builder blendDistanceMeters(double v) {
            this.blendDistanceMeters = v;
            return this;
        }

        public Builder maxChunkSamplesPerStep(int v) {
            this.maxChunkSamplesPerStep = v;
            return this;
        }

        public ClimateDomainConfig build() {
            return new ClimateDomainConfig(this);
        }
    }
}
