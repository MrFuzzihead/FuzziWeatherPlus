package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded terrain/orography tuning for M6.2d: orographic lift, rain shadow, low-level blocking/steering and
 * elevation lapse adjustment. Disabled by default to preserve M6.2c and older behavior.
 */
public final class TerrainConfig {

    public static final double MAX_HARD_ELEVATION_METERS = 8192.0D;

    public final boolean enabled;
    public final double orographicLiftGain;
    public final double orographicCloudGain;
    public final double rainShadowDryingGain;
    public final double blockingStrength;
    public final double terrainSteeringWeight;
    public final double elevationLapseKPerMeter;
    public final double maxElevationMeters;
    public final double orographicWindScaleMps;

    private TerrainConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.orographicLiftGain = clamp(finiteOrDefault(builder.orographicLiftGain, 1.0D), 0.0D, 3.0D);
        this.orographicCloudGain = clamp(finiteOrDefault(builder.orographicCloudGain, 1.0D), 0.0D, 3.0D);
        this.rainShadowDryingGain = clamp(finiteOrDefault(builder.rainShadowDryingGain, 0.5D), 0.0D, 2.0D);
        this.blockingStrength = clamp(finiteOrDefault(builder.blockingStrength, 0.35D), 0.0D, 1.0D);
        this.terrainSteeringWeight = clamp(finiteOrDefault(builder.terrainSteeringWeight, 0.25D), 0.0D, 1.0D);
        this.elevationLapseKPerMeter = clamp(finiteOrDefault(builder.elevationLapseKPerMeter, 0.0065D), 0.0D, 0.02D);
        this.maxElevationMeters = clamp(
            finiteOrDefault(builder.maxElevationMeters, 4096.0D),
            100.0D,
            MAX_HARD_ELEVATION_METERS);
        this.orographicWindScaleMps = clamp(finiteOrDefault(builder.orographicWindScaleMps, 8.0D), 1.0D, 30.0D);
    }

    public static TerrainConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    public static final class Builder {

        private boolean enabled;
        private double orographicLiftGain = 1.0D;
        private double orographicCloudGain = 1.0D;
        private double rainShadowDryingGain = 0.5D;
        private double blockingStrength = 0.35D;
        private double terrainSteeringWeight = 0.25D;
        private double elevationLapseKPerMeter = 0.0065D;
        private double maxElevationMeters = 4096.0D;
        private double orographicWindScaleMps = 8.0D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder orographicLiftGain(double value) {
            this.orographicLiftGain = value;
            return this;
        }

        public Builder orographicCloudGain(double value) {
            this.orographicCloudGain = value;
            return this;
        }

        public Builder rainShadowDryingGain(double value) {
            this.rainShadowDryingGain = value;
            return this;
        }

        public Builder blockingStrength(double value) {
            this.blockingStrength = value;
            return this;
        }

        public Builder terrainSteeringWeight(double value) {
            this.terrainSteeringWeight = value;
            return this;
        }

        public Builder elevationLapseKPerMeter(double value) {
            this.elevationLapseKPerMeter = value;
            return this;
        }

        public Builder maxElevationMeters(double value) {
            this.maxElevationMeters = value;
            return this;
        }

        public Builder orographicWindScaleMps(double value) {
            this.orographicWindScaleMps = value;
            return this;
        }

        public TerrainConfig build() {
            return new TerrainConfig(this);
        }
    }
}
