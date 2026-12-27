package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/** Opt-in forecast-derived probabilistic warning lifecycle tuning for M6.3e; disabled by default, pure backend only. */
public final class PredictiveWarningConfig {

    public final boolean enabled;
    public final double minProbability01;
    public final double minConfidence01;
    public final double issueCooldownSeconds;
    public final double updateCooldownSeconds;
    public final double warningDurationSeconds;
    public final double maxLeadSeconds;
    public final int maxWarnings;

    private PredictiveWarningConfig(Builder b) {
        this.enabled = b.enabled;
        this.minProbability01 = clamp(finite(b.minProbability01, 0.35D), 0.0D, 1.0D);
        this.minConfidence01 = clamp(finite(b.minConfidence01, 0.35D), 0.0D, 1.0D);
        this.issueCooldownSeconds = clamp(finite(b.issueCooldownSeconds, 30.0D), 0.0D, 3600.0D);
        this.updateCooldownSeconds = clamp(finite(b.updateCooldownSeconds, 10.0D), 0.0D, 3600.0D);
        this.warningDurationSeconds = clamp(finite(b.warningDurationSeconds, 180.0D), 10.0D, 3600.0D);
        this.maxLeadSeconds = clamp(finite(b.maxLeadSeconds, 1800.0D), 30.0D, 7200.0D);
        this.maxWarnings = clampInt(b.maxWarnings, 1, 128);
    }

    public static PredictiveWarningConfig defaults() {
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
        private double minProbability01 = 0.35D;
        private double minConfidence01 = 0.35D;
        private double issueCooldownSeconds = 30.0D;
        private double updateCooldownSeconds = 10.0D;
        private double warningDurationSeconds = 180.0D;
        private double maxLeadSeconds = 1800.0D;
        private int maxWarnings = 32;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder minProbability01(double v) {
            this.minProbability01 = v;
            return this;
        }

        public Builder minConfidence01(double v) {
            this.minConfidence01 = v;
            return this;
        }

        public Builder issueCooldownSeconds(double v) {
            this.issueCooldownSeconds = v;
            return this;
        }

        public Builder updateCooldownSeconds(double v) {
            this.updateCooldownSeconds = v;
            return this;
        }

        public Builder warningDurationSeconds(double v) {
            this.warningDurationSeconds = v;
            return this;
        }

        public Builder maxLeadSeconds(double v) {
            this.maxLeadSeconds = v;
            return this;
        }

        public Builder maxWarnings(int v) {
            this.maxWarnings = v;
            return this;
        }

        public PredictiveWarningConfig build() {
            return new PredictiveWarningConfig(this);
        }
    }
}
