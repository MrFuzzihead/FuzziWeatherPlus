package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/** Bounded tuning for observed-hazard warning/alert lifecycle. Disabled by default. */
public final class WarningConfig {

    public final boolean enabled;
    public final int maxWarnings;
    public final double issueCooldownSeconds;
    public final double updateCooldownSeconds;
    public final double warningDurationSeconds;
    public final double minIntensity01;
    public final double minConfidence01;
    public final double polygonPaddingMeters;
    public final double baseConfidence;
    public final double intensityConfidenceWeight;
    public final double severityConfidenceWeight;

    private WarningConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.maxWarnings = clampInt(builder.maxWarnings, 8, 256);
        this.issueCooldownSeconds = clamp(finiteOrDefault(builder.issueCooldownSeconds, 30.0D), 0.0D, 3600.0D);
        this.updateCooldownSeconds = clamp(finiteOrDefault(builder.updateCooldownSeconds, 10.0D), 0.0D, 3600.0D);
        this.warningDurationSeconds = clamp(finiteOrDefault(builder.warningDurationSeconds, 180.0D), 10.0D, 3600.0D);
        this.minIntensity01 = clamp(finiteOrDefault(builder.minIntensity01, 0.3D), 0.0D, 1.0D);
        this.minConfidence01 = clamp(finiteOrDefault(builder.minConfidence01, 0.45D), 0.0D, 1.0D);
        this.polygonPaddingMeters = clamp(finiteOrDefault(builder.polygonPaddingMeters, 25.0D), 0.0D, 500.0D);
        this.baseConfidence = clamp(finiteOrDefault(builder.baseConfidence, 0.4D), 0.0D, 1.0D);
        this.intensityConfidenceWeight = clamp(finiteOrDefault(builder.intensityConfidenceWeight, 0.4D), 0.0D, 1.0D);
        this.severityConfidenceWeight = clamp(finiteOrDefault(builder.severityConfidenceWeight, 0.2D), 0.0D, 1.0D);
    }

    public static WarningConfig defaults() {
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
        private int maxWarnings = 64;
        private double issueCooldownSeconds = 30.0D;
        private double updateCooldownSeconds = 10.0D;
        private double warningDurationSeconds = 180.0D;
        private double minIntensity01 = 0.3D;
        private double minConfidence01 = 0.45D;
        private double polygonPaddingMeters = 25.0D;
        private double baseConfidence = 0.4D;
        private double intensityConfidenceWeight = 0.4D;
        private double severityConfidenceWeight = 0.2D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder maxWarnings(int value) {
            this.maxWarnings = value;
            return this;
        }

        public Builder issueCooldownSeconds(double value) {
            this.issueCooldownSeconds = value;
            return this;
        }

        public Builder updateCooldownSeconds(double value) {
            this.updateCooldownSeconds = value;
            return this;
        }

        public Builder warningDurationSeconds(double value) {
            this.warningDurationSeconds = value;
            return this;
        }

        public Builder minIntensity01(double value) {
            this.minIntensity01 = value;
            return this;
        }

        public Builder minConfidence01(double value) {
            this.minConfidence01 = value;
            return this;
        }

        public Builder polygonPaddingMeters(double value) {
            this.polygonPaddingMeters = value;
            return this;
        }

        public Builder baseConfidence(double value) {
            this.baseConfidence = value;
            return this;
        }

        public Builder intensityConfidenceWeight(double value) {
            this.intensityConfidenceWeight = value;
            return this;
        }

        public Builder severityConfidenceWeight(double value) {
            this.severityConfidenceWeight = value;
            return this;
        }

        public WarningConfig build() {
            return new WarningConfig(this);
        }
    }
}
