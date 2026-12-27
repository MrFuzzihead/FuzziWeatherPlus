package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Opt-in bounded land-memory/surface-hydrology tuning for M6.3d. Disabled by default. Extends the single-column
 * surface hydrology with runoff, lateral soil-water/river routing and flood-storage proxies and wet/dry spell memory.
 * No Minecraft block/fluid placement, damage or crop/soil gameplay is performed.
 */
public final class HydrologyConfig {

    public final boolean enabled;
    public final double runoffFraction;
    public final double lateralTransportPerHour;
    public final double riverRoutingGain;
    public final double floodThreshold01;
    public final double floodSpillPerHour;
    public final double floodDrainPerHour;
    public final double wetDryMemoryPerHour;
    public final double spellMemoryPerHour;
    public final double wetThreshold01;
    public final double dryThreshold01;
    public final double maxSpellSeconds;

    private HydrologyConfig(Builder b) {
        this.enabled = b.enabled;
        this.runoffFraction = clamp(finite(b.runoffFraction, 0.35D), 0.0D, 1.0D);
        this.lateralTransportPerHour = clamp(finite(b.lateralTransportPerHour, 0.15D), 0.0D, 2.0D);
        this.riverRoutingGain = clamp(finite(b.riverRoutingGain, 0.40D), 0.0D, 2.0D);
        this.floodThreshold01 = clamp(finite(b.floodThreshold01, 0.75D), 0.05D, 1.0D);
        this.floodSpillPerHour = clamp(finite(b.floodSpillPerHour, 0.20D), 0.0D, 2.0D);
        this.floodDrainPerHour = clamp(finite(b.floodDrainPerHour, 0.05D), 0.0D, 1.0D);
        this.wetDryMemoryPerHour = clamp(finite(b.wetDryMemoryPerHour, 0.03D), 0.0D, 0.5D);
        this.spellMemoryPerHour = clamp(finite(b.spellMemoryPerHour, 0.05D), 0.0D, 0.5D);
        this.wetThreshold01 = clamp(finite(b.wetThreshold01, 0.55D), 0.2D, 0.95D);
        double dryThreshold = clamp(finite(b.dryThreshold01, 0.35D), 0.05D, 0.8D);
        if (dryThreshold >= this.wetThreshold01) {
            dryThreshold = Math.max(0.05D, this.wetThreshold01 - 0.05D);
        }
        this.dryThreshold01 = dryThreshold;
        this.maxSpellSeconds = clamp(finite(b.maxSpellSeconds, 2592000.0D), 3600.0D, 31536000.0D);
    }

    public static HydrologyConfig defaults() {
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
        private double runoffFraction = 0.35D;
        private double lateralTransportPerHour = 0.15D;
        private double riverRoutingGain = 0.40D;
        private double floodThreshold01 = 0.75D;
        private double floodSpillPerHour = 0.20D;
        private double floodDrainPerHour = 0.05D;
        private double wetDryMemoryPerHour = 0.03D;
        private double spellMemoryPerHour = 0.05D;
        private double wetThreshold01 = 0.55D;
        private double dryThreshold01 = 0.35D;
        private double maxSpellSeconds = 2592000.0D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder runoffFraction(double v) {
            this.runoffFraction = v;
            return this;
        }

        public Builder lateralTransportPerHour(double v) {
            this.lateralTransportPerHour = v;
            return this;
        }

        public Builder riverRoutingGain(double v) {
            this.riverRoutingGain = v;
            return this;
        }

        public Builder floodThreshold01(double v) {
            this.floodThreshold01 = v;
            return this;
        }

        public Builder floodSpillPerHour(double v) {
            this.floodSpillPerHour = v;
            return this;
        }

        public Builder floodDrainPerHour(double v) {
            this.floodDrainPerHour = v;
            return this;
        }

        public Builder wetDryMemoryPerHour(double v) {
            this.wetDryMemoryPerHour = v;
            return this;
        }

        public Builder spellMemoryPerHour(double v) {
            this.spellMemoryPerHour = v;
            return this;
        }

        public Builder wetThreshold01(double v) {
            this.wetThreshold01 = v;
            return this;
        }

        public Builder dryThreshold01(double v) {
            this.dryThreshold01 = v;
            return this;
        }

        public Builder maxSpellSeconds(double v) {
            this.maxSpellSeconds = v;
            return this;
        }

        public HydrologyConfig build() {
            return new HydrologyConfig(this);
        }
    }
}
