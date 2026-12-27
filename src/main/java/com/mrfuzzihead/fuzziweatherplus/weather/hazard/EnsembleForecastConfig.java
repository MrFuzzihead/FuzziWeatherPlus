package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Opt-in bounded deterministic ensemble forecast tuning for M6.3e. Disabled by default; this is a bounded
 * member/perturbation proxy, not full NWP/PDE and never forecasts future tornado genesis/path/EF/ETA.
 */
public final class EnsembleForecastConfig {

    public final boolean enabled;
    public final int memberCount;
    public final double horizonSeconds;
    public final double perturbationScale01;
    public final double speedPerturbationFraction;
    public final double radiusPerturbationFraction;
    public final double headingSpreadDegrees;
    public final double spreadInflation;
    public final double maxSpreadMeters;
    public final double covarianceRelaxPerSecond;
    public final double hazardProbabilityThreshold01;
    public final double forecastRecordIntervalSeconds;

    private EnsembleForecastConfig(Builder b) {
        this.enabled = b.enabled;
        this.memberCount = clampInt(b.memberCount, 2, 32);
        this.horizonSeconds = clamp(finite(b.horizonSeconds, 1800.0D), 60.0D, 7200.0D);
        this.perturbationScale01 = clamp(finite(b.perturbationScale01, 0.15D), 0.0D, 1.0D);
        this.speedPerturbationFraction = clamp(finite(b.speedPerturbationFraction, 0.20D), 0.0D, 1.0D);
        this.radiusPerturbationFraction = clamp(finite(b.radiusPerturbationFraction, 0.15D), 0.0D, 1.0D);
        this.headingSpreadDegrees = clamp(finite(b.headingSpreadDegrees, 20.0D), 0.0D, 90.0D);
        this.spreadInflation = clamp(finite(b.spreadInflation, 0.05D), 0.0D, 0.5D);
        this.maxSpreadMeters = clamp(finite(b.maxSpreadMeters, 1500.0D), 10.0D, 10000.0D);
        this.covarianceRelaxPerSecond = clamp(finite(b.covarianceRelaxPerSecond, 0.002D), 0.0D, 0.1D);
        this.hazardProbabilityThreshold01 = clamp(finite(b.hazardProbabilityThreshold01, 0.35D), 0.0D, 1.0D);
        this.forecastRecordIntervalSeconds = clamp(finite(b.forecastRecordIntervalSeconds, 10.0D), 1.0D, 3600.0D);
    }

    public static EnsembleForecastConfig defaults() {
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
        private int memberCount = 12;
        private double horizonSeconds = 1800.0D;
        private double perturbationScale01 = 0.15D;
        private double speedPerturbationFraction = 0.20D;
        private double radiusPerturbationFraction = 0.15D;
        private double headingSpreadDegrees = 20.0D;
        private double spreadInflation = 0.05D;
        private double maxSpreadMeters = 1500.0D;
        private double covarianceRelaxPerSecond = 0.002D;
        private double hazardProbabilityThreshold01 = 0.35D;
        private double forecastRecordIntervalSeconds = 10.0D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder memberCount(int v) {
            this.memberCount = v;
            return this;
        }

        public Builder horizonSeconds(double v) {
            this.horizonSeconds = v;
            return this;
        }

        public Builder perturbationScale01(double v) {
            this.perturbationScale01 = v;
            return this;
        }

        public Builder speedPerturbationFraction(double v) {
            this.speedPerturbationFraction = v;
            return this;
        }

        public Builder radiusPerturbationFraction(double v) {
            this.radiusPerturbationFraction = v;
            return this;
        }

        public Builder headingSpreadDegrees(double v) {
            this.headingSpreadDegrees = v;
            return this;
        }

        public Builder spreadInflation(double v) {
            this.spreadInflation = v;
            return this;
        }

        public Builder maxSpreadMeters(double v) {
            this.maxSpreadMeters = v;
            return this;
        }

        public Builder covarianceRelaxPerSecond(double v) {
            this.covarianceRelaxPerSecond = v;
            return this;
        }

        public Builder hazardProbabilityThreshold01(double v) {
            this.hazardProbabilityThreshold01 = v;
            return this;
        }

        public Builder forecastRecordIntervalSeconds(double v) {
            this.forecastRecordIntervalSeconds = v;
            return this;
        }

        public EnsembleForecastConfig build() {
            return new EnsembleForecastConfig(this);
        }
    }
}
