package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Opt-in bounded deterministic assimilation tuning for M6.3e. Disabled by default; this is a bounded diagonal
 * EK-like analysis proxy, not a full EnKF or real-data/NWP assimilation system.
 */
public final class AssimilationConfig {

    public final boolean enabled;
    public final double observationWeight;
    public final double maxInnovationMeters;
    public final double maxVelocityInnovationMps;
    public final double maxEnvironmentInnovation;
    public final double initialCovariance01;
    public final double covarianceFloor01;
    public final double covarianceCeiling01;
    public final double covarianceGrowthPerSecond;
    public final double assimilationIntervalSeconds;

    private AssimilationConfig(Builder b) {
        this.enabled = b.enabled;
        this.observationWeight = clamp(finite(b.observationWeight, 0.35D), 0.0D, 1.0D);
        this.maxInnovationMeters = clamp(finite(b.maxInnovationMeters, 250.0D), 1.0D, 5000.0D);
        this.maxVelocityInnovationMps = clamp(finite(b.maxVelocityInnovationMps, 8.0D), 0.0D, 100.0D);
        this.maxEnvironmentInnovation = clamp(finite(b.maxEnvironmentInnovation, 0.5D), 0.0D, 5.0D);
        this.initialCovariance01 = clamp(finite(b.initialCovariance01, 0.6D), 0.01D, 1.0D);
        double floor = clamp(finite(b.covarianceFloor01, 0.05D), 0.0D, 0.5D);
        this.covarianceCeiling01 = clamp(finite(b.covarianceCeiling01, 1.0D), 0.05D, 1.0D);
        if (floor >= this.covarianceCeiling01) {
            floor = Math.max(0.0D, this.covarianceCeiling01 - 0.05D);
        }
        this.covarianceFloor01 = floor;
        this.covarianceGrowthPerSecond = clamp(finite(b.covarianceGrowthPerSecond, 0.0005D), 0.0D, 0.05D);
        this.assimilationIntervalSeconds = clamp(finite(b.assimilationIntervalSeconds, 10.0D), 1.0D, 3600.0D);
    }

    public static AssimilationConfig defaults() {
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

    public static final class Builder {

        private boolean enabled;
        private double observationWeight = 0.35D;
        private double maxInnovationMeters = 250.0D;
        private double maxVelocityInnovationMps = 8.0D;
        private double maxEnvironmentInnovation = 0.5D;
        private double initialCovariance01 = 0.6D;
        private double covarianceFloor01 = 0.05D;
        private double covarianceCeiling01 = 1.0D;
        private double covarianceGrowthPerSecond = 0.0005D;
        private double assimilationIntervalSeconds = 10.0D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder observationWeight(double v) {
            this.observationWeight = v;
            return this;
        }

        public Builder maxInnovationMeters(double v) {
            this.maxInnovationMeters = v;
            return this;
        }

        public Builder maxVelocityInnovationMps(double v) {
            this.maxVelocityInnovationMps = v;
            return this;
        }

        public Builder maxEnvironmentInnovation(double v) {
            this.maxEnvironmentInnovation = v;
            return this;
        }

        public Builder initialCovariance01(double v) {
            this.initialCovariance01 = v;
            return this;
        }

        public Builder covarianceFloor01(double v) {
            this.covarianceFloor01 = v;
            return this;
        }

        public Builder covarianceCeiling01(double v) {
            this.covarianceCeiling01 = v;
            return this;
        }

        public Builder covarianceGrowthPerSecond(double v) {
            this.covarianceGrowthPerSecond = v;
            return this;
        }

        public Builder assimilationIntervalSeconds(double v) {
            this.assimilationIntervalSeconds = v;
            return this;
        }

        public AssimilationConfig build() {
            return new AssimilationConfig(this);
        }
    }
}
