package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Opt-in bounded ocean-memory/coupling tuning for M6.3d. Disabled by default; this is a coarse ocean proxy, not a
 * full ocean PDE/GCM or observational data assimilation.
 */
public final class OceanMemoryConfig {

    public final boolean enabled;
    public final double mixedLayerDepthMeters;
    public final double sstRelaxPerHour;
    public final double maxSstAnomalyC;
    public final double sstSeedAmplitudeC;
    public final double heatTransportGain;
    public final double currentSpeedMps;
    public final double maxCurrentMps;
    public final double currentMeanderGain;
    public final double currentPeriodDays;
    public final double recyclingGain;
    public final double recyclingDistanceMeters;
    public final double recyclingMoisturePerSecond;
    public final double maxRecycling01;

    private OceanMemoryConfig(Builder b) {
        this.enabled = b.enabled;
        this.mixedLayerDepthMeters = clamp(finite(b.mixedLayerDepthMeters, 50.0D), 5.0D, 500.0D);
        this.sstRelaxPerHour = clamp(finite(b.sstRelaxPerHour, 0.02D), 0.0D, 0.5D);
        this.maxSstAnomalyC = clamp(finite(b.maxSstAnomalyC, 4.0D), 0.05D, 12.0D);
        this.sstSeedAmplitudeC = clamp(finite(b.sstSeedAmplitudeC, 1.5D), 0.0D, 8.0D);
        this.heatTransportGain = clamp(finite(b.heatTransportGain, 0.15D), 0.0D, 1.0D);
        this.currentSpeedMps = clamp(finite(b.currentSpeedMps, 0.25D), 0.0D, 3.0D);
        this.maxCurrentMps = clamp(finite(b.maxCurrentMps, 1.0D), 0.0D, 10.0D);
        this.currentMeanderGain = clamp(finite(b.currentMeanderGain, 0.30D), 0.0D, 1.0D);
        this.currentPeriodDays = clamp(finite(b.currentPeriodDays, 40.0D), 2.0D, 365.0D);
        this.recyclingGain = clamp(finite(b.recyclingGain, 0.40D), 0.0D, 1.0D);
        this.recyclingDistanceMeters = clamp(finite(b.recyclingDistanceMeters, 1024.0D), 128.0D, 8192.0D);
        this.recyclingMoisturePerSecond = clamp(finite(b.recyclingMoisturePerSecond, 0.0004D), 0.0D, 0.01D);
        this.maxRecycling01 = clamp(finite(b.maxRecycling01, 0.50D), 0.0D, 1.0D);
    }

    public static OceanMemoryConfig defaults() {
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
        private double mixedLayerDepthMeters = 50.0D;
        private double sstRelaxPerHour = 0.02D;
        private double maxSstAnomalyC = 4.0D;
        private double sstSeedAmplitudeC = 1.5D;
        private double heatTransportGain = 0.15D;
        private double currentSpeedMps = 0.25D;
        private double maxCurrentMps = 1.0D;
        private double currentMeanderGain = 0.30D;
        private double currentPeriodDays = 40.0D;
        private double recyclingGain = 0.40D;
        private double recyclingDistanceMeters = 1024.0D;
        private double recyclingMoisturePerSecond = 0.0004D;
        private double maxRecycling01 = 0.50D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder mixedLayerDepthMeters(double v) {
            this.mixedLayerDepthMeters = v;
            return this;
        }

        public Builder sstRelaxPerHour(double v) {
            this.sstRelaxPerHour = v;
            return this;
        }

        public Builder maxSstAnomalyC(double v) {
            this.maxSstAnomalyC = v;
            return this;
        }

        public Builder sstSeedAmplitudeC(double v) {
            this.sstSeedAmplitudeC = v;
            return this;
        }

        public Builder heatTransportGain(double v) {
            this.heatTransportGain = v;
            return this;
        }

        public Builder currentSpeedMps(double v) {
            this.currentSpeedMps = v;
            return this;
        }

        public Builder maxCurrentMps(double v) {
            this.maxCurrentMps = v;
            return this;
        }

        public Builder currentMeanderGain(double v) {
            this.currentMeanderGain = v;
            return this;
        }

        public Builder currentPeriodDays(double v) {
            this.currentPeriodDays = v;
            return this;
        }

        public Builder recyclingGain(double v) {
            this.recyclingGain = v;
            return this;
        }

        public Builder recyclingDistanceMeters(double v) {
            this.recyclingDistanceMeters = v;
            return this;
        }

        public Builder recyclingMoisturePerSecond(double v) {
            this.recyclingMoisturePerSecond = v;
            return this;
        }

        public Builder maxRecycling01(double v) {
            this.maxRecycling01 = v;
            return this;
        }

        public OceanMemoryConfig build() {
            return new OceanMemoryConfig(this);
        }
    }
}
