package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Bounded tuning for observed/current hazard footprints. Disabled by default so existing runtime/report/app behavior
 * and file counts remain unchanged. All values clamp finite.
 */
public final class HazardConfig {

    public final boolean enabled;
    public final int maxHazards;
    public final double tornadoDurationSeconds;
    public final double downburstDurationSeconds;
    public final double hailDurationSeconds;
    public final double floodDurationSeconds;
    public final double lightningDurationSeconds;
    public final double downburstMinDowndraft01;
    public final double downburstMinWindMps;
    public final double downburstLengthFactor;
    public final double downburstWidthFactor;
    public final double hailMinIntensity01;
    public final double hailLengthFactor;
    public final double hailWidthFactor;
    public final double floodMinRainRate01;
    public final double floodRadiusFactor;
    public final double lightningRadiusMeters;
    public final double tornadoRadiusScale;
    public final double tornadoMinPeakWindMps;
    public final double maxRadiusMeters;
    public final double maxLengthMeters;

    private HazardConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.maxHazards = clampInt(builder.maxHazards, 8, 256);
        this.tornadoDurationSeconds = clamp(finiteOrDefault(builder.tornadoDurationSeconds, 180.0D), 10.0D, 3600.0D);
        this.downburstDurationSeconds = clamp(
            finiteOrDefault(builder.downburstDurationSeconds, 120.0D),
            10.0D,
            3600.0D);
        this.hailDurationSeconds = clamp(finiteOrDefault(builder.hailDurationSeconds, 150.0D), 10.0D, 3600.0D);
        this.floodDurationSeconds = clamp(finiteOrDefault(builder.floodDurationSeconds, 300.0D), 10.0D, 3600.0D);
        this.lightningDurationSeconds = clamp(finiteOrDefault(builder.lightningDurationSeconds, 90.0D), 10.0D, 3600.0D);
        this.downburstMinDowndraft01 = clamp(finiteOrDefault(builder.downburstMinDowndraft01, 0.35D), 0.0D, 1.0D);
        this.downburstMinWindMps = clamp(finiteOrDefault(builder.downburstMinWindMps, 15.0D), 0.0D, 100.0D);
        this.downburstLengthFactor = clamp(finiteOrDefault(builder.downburstLengthFactor, 2.5D), 0.5D, 8.0D);
        this.downburstWidthFactor = clamp(finiteOrDefault(builder.downburstWidthFactor, 0.8D), 0.2D, 4.0D);
        this.hailMinIntensity01 = clamp(finiteOrDefault(builder.hailMinIntensity01, 0.15D), 0.0D, 1.0D);
        this.hailLengthFactor = clamp(finiteOrDefault(builder.hailLengthFactor, 2.0D), 0.5D, 8.0D);
        this.hailWidthFactor = clamp(finiteOrDefault(builder.hailWidthFactor, 0.6D), 0.2D, 4.0D);
        this.floodMinRainRate01 = clamp(finiteOrDefault(builder.floodMinRainRate01, 0.45D), 0.0D, 1.0D);
        this.floodRadiusFactor = clamp(finiteOrDefault(builder.floodRadiusFactor, 1.0D), 0.2D, 4.0D);
        this.lightningRadiusMeters = clamp(finiteOrDefault(builder.lightningRadiusMeters, 300.0D), 50.0D, 2000.0D);
        this.tornadoRadiusScale = clamp(finiteOrDefault(builder.tornadoRadiusScale, 1.0D), 0.1D, 4.0D);
        this.tornadoMinPeakWindMps = clamp(finiteOrDefault(builder.tornadoMinPeakWindMps, 18.0D), 0.0D, 100.0D);
        this.maxRadiusMeters = clamp(finiteOrDefault(builder.maxRadiusMeters, 4096.0D), 100.0D, 20000.0D);
        this.maxLengthMeters = clamp(finiteOrDefault(builder.maxLengthMeters, 16384.0D), 100.0D, 50000.0D);
    }

    public static HazardConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public double durationFor(HazardType type) {
        if (type == null) return downburstDurationSeconds;
        switch (type) {
            case TORNADO:
                return tornadoDurationSeconds;
            case DOWNBURST_WIND:
                return downburstDurationSeconds;
            case HAIL:
                return hailDurationSeconds;
            case HEAVY_RAIN_FLASH_FLOOD:
                return floodDurationSeconds;
            case LIGHTNING_RISK:
                return lightningDurationSeconds;
            default:
                return downburstDurationSeconds;
        }
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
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
        private int maxHazards = 64;
        private double tornadoDurationSeconds = 180.0D;
        private double downburstDurationSeconds = 120.0D;
        private double hailDurationSeconds = 150.0D;
        private double floodDurationSeconds = 300.0D;
        private double lightningDurationSeconds = 90.0D;
        private double downburstMinDowndraft01 = 0.35D;
        private double downburstMinWindMps = 15.0D;
        private double downburstLengthFactor = 2.5D;
        private double downburstWidthFactor = 0.8D;
        private double hailMinIntensity01 = 0.15D;
        private double hailLengthFactor = 2.0D;
        private double hailWidthFactor = 0.6D;
        private double floodMinRainRate01 = 0.45D;
        private double floodRadiusFactor = 1.0D;
        private double lightningRadiusMeters = 300.0D;
        private double tornadoRadiusScale = 1.0D;
        private double tornadoMinPeakWindMps = 18.0D;
        private double maxRadiusMeters = 4096.0D;
        private double maxLengthMeters = 16384.0D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder maxHazards(int value) {
            this.maxHazards = value;
            return this;
        }

        public Builder tornadoDurationSeconds(double value) {
            this.tornadoDurationSeconds = value;
            return this;
        }

        public Builder downburstDurationSeconds(double value) {
            this.downburstDurationSeconds = value;
            return this;
        }

        public Builder hailDurationSeconds(double value) {
            this.hailDurationSeconds = value;
            return this;
        }

        public Builder floodDurationSeconds(double value) {
            this.floodDurationSeconds = value;
            return this;
        }

        public Builder lightningDurationSeconds(double value) {
            this.lightningDurationSeconds = value;
            return this;
        }

        public Builder downburstMinDowndraft01(double value) {
            this.downburstMinDowndraft01 = value;
            return this;
        }

        public Builder downburstMinWindMps(double value) {
            this.downburstMinWindMps = value;
            return this;
        }

        public Builder downburstLengthFactor(double value) {
            this.downburstLengthFactor = value;
            return this;
        }

        public Builder downburstWidthFactor(double value) {
            this.downburstWidthFactor = value;
            return this;
        }

        public Builder hailMinIntensity01(double value) {
            this.hailMinIntensity01 = value;
            return this;
        }

        public Builder hailLengthFactor(double value) {
            this.hailLengthFactor = value;
            return this;
        }

        public Builder hailWidthFactor(double value) {
            this.hailWidthFactor = value;
            return this;
        }

        public Builder floodMinRainRate01(double value) {
            this.floodMinRainRate01 = value;
            return this;
        }

        public Builder floodRadiusFactor(double value) {
            this.floodRadiusFactor = value;
            return this;
        }

        public Builder lightningRadiusMeters(double value) {
            this.lightningRadiusMeters = value;
            return this;
        }

        public Builder tornadoRadiusScale(double value) {
            this.tornadoRadiusScale = value;
            return this;
        }

        public Builder tornadoMinPeakWindMps(double value) {
            this.tornadoMinPeakWindMps = value;
            return this;
        }

        public Builder maxRadiusMeters(double value) {
            this.maxRadiusMeters = value;
            return this;
        }

        public Builder maxLengthMeters(double value) {
            this.maxLengthMeters = value;
            return this;
        }

        public HazardConfig build() {
            return new HazardConfig(this);
        }
    }
}
