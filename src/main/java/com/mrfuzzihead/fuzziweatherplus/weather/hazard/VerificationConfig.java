package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Bounded tuning for forecast uncertainty windows and forecast/warning verification. Disabled by default to preserve
 * existing app/runtime outputs and file counts. All values clamp finite.
 */
public final class VerificationConfig {

    public final boolean enabled;
    public final double forecastRecordIntervalSeconds;
    public final int maxForecastRecords;
    public final int maxWarningRecords;
    public final double arrivalToleranceSeconds;
    public final double etaToleranceSeconds;
    public final double rangeToleranceMeters;
    public final double uncertaintyHeadingSpreadDegrees;
    public final double uncertaintySpeedFraction;
    public final double uncertaintyLateralMeters;
    public final double uncertaintyRadiusFraction;
    public final double maxUncertaintyMeters;

    private VerificationConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.forecastRecordIntervalSeconds = clamp(
            finiteOrDefault(builder.forecastRecordIntervalSeconds, 15.0D),
            1.0D,
            3600.0D);
        this.maxForecastRecords = clampInt(builder.maxForecastRecords, 16, 2048);
        this.maxWarningRecords = clampInt(builder.maxWarningRecords, 16, 1024);
        this.arrivalToleranceSeconds = clamp(finiteOrDefault(builder.arrivalToleranceSeconds, 60.0D), 0.0D, 3600.0D);
        this.etaToleranceSeconds = clamp(finiteOrDefault(builder.etaToleranceSeconds, 120.0D), 0.0D, 7200.0D);
        this.rangeToleranceMeters = clamp(finiteOrDefault(builder.rangeToleranceMeters, 150.0D), 0.0D, 8192.0D);
        this.uncertaintyHeadingSpreadDegrees = clamp(
            finiteOrDefault(builder.uncertaintyHeadingSpreadDegrees, 15.0D),
            0.0D,
            60.0D);
        this.uncertaintySpeedFraction = clamp(finiteOrDefault(builder.uncertaintySpeedFraction, 0.2D), 0.0D, 0.8D);
        this.uncertaintyLateralMeters = clamp(finiteOrDefault(builder.uncertaintyLateralMeters, 150.0D), 0.0D, 4096.0D);
        this.uncertaintyRadiusFraction = clamp(finiteOrDefault(builder.uncertaintyRadiusFraction, 0.15D), 0.0D, 0.8D);
        this.maxUncertaintyMeters = clamp(finiteOrDefault(builder.maxUncertaintyMeters, 4096.0D), 100.0D, 20000.0D);
    }

    public static VerificationConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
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
        private double forecastRecordIntervalSeconds = 15.0D;
        private int maxForecastRecords = 256;
        private int maxWarningRecords = 128;
        private double arrivalToleranceSeconds = 60.0D;
        private double etaToleranceSeconds = 120.0D;
        private double rangeToleranceMeters = 150.0D;
        private double uncertaintyHeadingSpreadDegrees = 15.0D;
        private double uncertaintySpeedFraction = 0.2D;
        private double uncertaintyLateralMeters = 150.0D;
        private double uncertaintyRadiusFraction = 0.15D;
        private double maxUncertaintyMeters = 4096.0D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder forecastRecordIntervalSeconds(double value) {
            this.forecastRecordIntervalSeconds = value;
            return this;
        }

        public Builder maxForecastRecords(int value) {
            this.maxForecastRecords = value;
            return this;
        }

        public Builder maxWarningRecords(int value) {
            this.maxWarningRecords = value;
            return this;
        }

        public Builder arrivalToleranceSeconds(double value) {
            this.arrivalToleranceSeconds = value;
            return this;
        }

        public Builder etaToleranceSeconds(double value) {
            this.etaToleranceSeconds = value;
            return this;
        }

        public Builder rangeToleranceMeters(double value) {
            this.rangeToleranceMeters = value;
            return this;
        }

        public Builder uncertaintyHeadingSpreadDegrees(double value) {
            this.uncertaintyHeadingSpreadDegrees = value;
            return this;
        }

        public Builder uncertaintySpeedFraction(double value) {
            this.uncertaintySpeedFraction = value;
            return this;
        }

        public Builder uncertaintyLateralMeters(double value) {
            this.uncertaintyLateralMeters = value;
            return this;
        }

        public Builder uncertaintyRadiusFraction(double value) {
            this.uncertaintyRadiusFraction = value;
            return this;
        }

        public Builder maxUncertaintyMeters(double value) {
            this.maxUncertaintyMeters = value;
            return this;
        }

        public VerificationConfig build() {
            return new VerificationConfig(this);
        }
    }
}
