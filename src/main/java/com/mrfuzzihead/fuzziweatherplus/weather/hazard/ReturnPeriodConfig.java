package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Opt-in bounded self-climatology/return-period tuning for M6.3e; disabled by default, no real-world calibration
 * claims.
 */
public final class ReturnPeriodConfig {

    public final boolean enabled;
    public final int minSamples;
    public final int maxSamples;
    public final double minReturnPeriodYears;
    public final double maxReturnPeriodYears;
    public final double calibrationRecordIntervalSeconds;
    public final int reliabilityBins;

    private ReturnPeriodConfig(Builder b) {
        this.enabled = b.enabled;
        this.minSamples = clampInt(b.minSamples, 2, 1000);
        this.maxSamples = clampInt(b.maxSamples, Math.max(8, this.minSamples), 5000);
        this.minReturnPeriodYears = clamp(finite(b.minReturnPeriodYears, 2.0D), 1.0D, 100.0D);
        this.maxReturnPeriodYears = clamp(finite(b.maxReturnPeriodYears, 100.0D), this.minReturnPeriodYears, 10000.0D);
        this.calibrationRecordIntervalSeconds = clamp(finite(b.calibrationRecordIntervalSeconds, 10.0D), 1.0D, 3600.0D);
        this.reliabilityBins = clampInt(b.reliabilityBins, 2, 10);
    }

    public static ReturnPeriodConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    public static final class Builder {

        private boolean enabled;
        private int minSamples = 8;
        private int maxSamples = 256;
        private double minReturnPeriodYears = 2.0D;
        private double maxReturnPeriodYears = 100.0D;
        private double calibrationRecordIntervalSeconds = 10.0D;
        private int reliabilityBins = 5;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder minSamples(int v) {
            this.minSamples = v;
            return this;
        }

        public Builder maxSamples(int v) {
            this.maxSamples = v;
            return this;
        }

        public Builder minReturnPeriodYears(double v) {
            this.minReturnPeriodYears = v;
            return this;
        }

        public Builder maxReturnPeriodYears(double v) {
            this.maxReturnPeriodYears = v;
            return this;
        }

        public Builder calibrationRecordIntervalSeconds(double v) {
            this.calibrationRecordIntervalSeconds = v;
            return this;
        }

        public Builder reliabilityBins(int v) {
            this.reliabilityBins = v;
            return this;
        }

        public ReturnPeriodConfig build() {
            return new ReturnPeriodConfig(this);
        }
    }
}
