package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Opt-in bounded deterministic multi-day/seasonal climate-regime tuning for M6.3d. Disabled by default.
 *
 * <p>
 * These are design-level deterministic proxies (ENSO/NAO-like modes, monsoon-like wet/dry seasonal regime, blocking,
 * jet-regime persistence, storm-track shifts and wet/dry spell memory). They use no observational data, data
 * assimilation or NWP and claim no calibrated operational skill.
 * </p>
 */
public final class ClimateRegimeConfig {

    public final boolean enabled;
    public final double ensoPeriodDays;
    public final double naoPeriodDays;
    public final double monsoonPeriodDays;
    public final double blockingPeriodDays;
    public final double jetRegimePeriodDays;
    public final double stormTrackShiftPeriodDays;
    public final double wetDrySpellPeriodDays;
    public final double ensoAmplitude;
    public final double naoAmplitude;
    public final double monsoonAmplitude;
    public final double blockingAmplitude;
    public final double jetRegimeAmplitude;
    public final double stormTrackShiftAmplitude;
    public final double wetDryMemoryAmplitude;
    public final double stormFrequencyModulation;
    public final double temperatureAnomalyScaleC;
    public final double moistureAnomalyScale01;
    public final double regimeRelaxationSeconds;
    public final double wetDryMemoryTauSeconds;
    public final double maxSpellSeconds;

    private ClimateRegimeConfig(Builder b) {
        this.enabled = b.enabled;
        this.ensoPeriodDays = clamp(finite(b.ensoPeriodDays, 1400.0D), 180.0D, 3650.0D);
        this.naoPeriodDays = clamp(finite(b.naoPeriodDays, 28.0D), 3.0D, 180.0D);
        this.monsoonPeriodDays = clamp(finite(b.monsoonPeriodDays, 180.0D), 30.0D, 365.0D);
        this.blockingPeriodDays = clamp(finite(b.blockingPeriodDays, 20.0D), 3.0D, 90.0D);
        this.jetRegimePeriodDays = clamp(finite(b.jetRegimePeriodDays, 12.0D), 2.0D, 60.0D);
        this.stormTrackShiftPeriodDays = clamp(finite(b.stormTrackShiftPeriodDays, 45.0D), 7.0D, 180.0D);
        this.wetDrySpellPeriodDays = clamp(finite(b.wetDrySpellPeriodDays, 18.0D), 3.0D, 90.0D);
        this.ensoAmplitude = clamp(finite(b.ensoAmplitude, 0.80D), 0.0D, 1.0D);
        this.naoAmplitude = clamp(finite(b.naoAmplitude, 0.70D), 0.0D, 1.0D);
        this.monsoonAmplitude = clamp(finite(b.monsoonAmplitude, 0.75D), 0.0D, 1.0D);
        this.blockingAmplitude = clamp(finite(b.blockingAmplitude, 0.60D), 0.0D, 1.0D);
        this.jetRegimeAmplitude = clamp(finite(b.jetRegimeAmplitude, 0.60D), 0.0D, 1.0D);
        this.stormTrackShiftAmplitude = clamp(finite(b.stormTrackShiftAmplitude, 0.50D), 0.0D, 1.0D);
        this.wetDryMemoryAmplitude = clamp(finite(b.wetDryMemoryAmplitude, 0.60D), 0.0D, 1.0D);
        this.stormFrequencyModulation = clamp(finite(b.stormFrequencyModulation, 0.35D), 0.0D, 0.9D);
        this.temperatureAnomalyScaleC = clamp(finite(b.temperatureAnomalyScaleC, 2.5D), 0.0D, 8.0D);
        this.moistureAnomalyScale01 = clamp(finite(b.moistureAnomalyScale01, 0.25D), 0.0D, 1.0D);
        this.regimeRelaxationSeconds = clamp(finite(b.regimeRelaxationSeconds, 1800.0D), 60.0D, 86400.0D);
        this.wetDryMemoryTauSeconds = clamp(finite(b.wetDryMemoryTauSeconds, 86400.0D), 3600.0D, 604800.0D);
        this.maxSpellSeconds = clamp(finite(b.maxSpellSeconds, 5184000.0D), 3600.0D, 31536000.0D);
    }

    public static ClimateRegimeConfig defaults() {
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
        private double ensoPeriodDays = 1400.0D;
        private double naoPeriodDays = 28.0D;
        private double monsoonPeriodDays = 180.0D;
        private double blockingPeriodDays = 20.0D;
        private double jetRegimePeriodDays = 12.0D;
        private double stormTrackShiftPeriodDays = 45.0D;
        private double wetDrySpellPeriodDays = 18.0D;
        private double ensoAmplitude = 0.80D;
        private double naoAmplitude = 0.70D;
        private double monsoonAmplitude = 0.75D;
        private double blockingAmplitude = 0.60D;
        private double jetRegimeAmplitude = 0.60D;
        private double stormTrackShiftAmplitude = 0.50D;
        private double wetDryMemoryAmplitude = 0.60D;
        private double stormFrequencyModulation = 0.35D;
        private double temperatureAnomalyScaleC = 2.5D;
        private double moistureAnomalyScale01 = 0.25D;
        private double regimeRelaxationSeconds = 1800.0D;
        private double wetDryMemoryTauSeconds = 86400.0D;
        private double maxSpellSeconds = 5184000.0D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder ensoPeriodDays(double v) {
            this.ensoPeriodDays = v;
            return this;
        }

        public Builder naoPeriodDays(double v) {
            this.naoPeriodDays = v;
            return this;
        }

        public Builder monsoonPeriodDays(double v) {
            this.monsoonPeriodDays = v;
            return this;
        }

        public Builder blockingPeriodDays(double v) {
            this.blockingPeriodDays = v;
            return this;
        }

        public Builder jetRegimePeriodDays(double v) {
            this.jetRegimePeriodDays = v;
            return this;
        }

        public Builder stormTrackShiftPeriodDays(double v) {
            this.stormTrackShiftPeriodDays = v;
            return this;
        }

        public Builder wetDrySpellPeriodDays(double v) {
            this.wetDrySpellPeriodDays = v;
            return this;
        }

        public Builder ensoAmplitude(double v) {
            this.ensoAmplitude = v;
            return this;
        }

        public Builder naoAmplitude(double v) {
            this.naoAmplitude = v;
            return this;
        }

        public Builder monsoonAmplitude(double v) {
            this.monsoonAmplitude = v;
            return this;
        }

        public Builder blockingAmplitude(double v) {
            this.blockingAmplitude = v;
            return this;
        }

        public Builder jetRegimeAmplitude(double v) {
            this.jetRegimeAmplitude = v;
            return this;
        }

        public Builder stormTrackShiftAmplitude(double v) {
            this.stormTrackShiftAmplitude = v;
            return this;
        }

        public Builder wetDryMemoryAmplitude(double v) {
            this.wetDryMemoryAmplitude = v;
            return this;
        }

        public Builder stormFrequencyModulation(double v) {
            this.stormFrequencyModulation = v;
            return this;
        }

        public Builder temperatureAnomalyScaleC(double v) {
            this.temperatureAnomalyScaleC = v;
            return this;
        }

        public Builder moistureAnomalyScale01(double v) {
            this.moistureAnomalyScale01 = v;
            return this;
        }

        public Builder regimeRelaxationSeconds(double v) {
            this.regimeRelaxationSeconds = v;
            return this;
        }

        public Builder wetDryMemoryTauSeconds(double v) {
            this.wetDryMemoryTauSeconds = v;
            return this;
        }

        public Builder maxSpellSeconds(double v) {
            this.maxSpellSeconds = v;
            return this;
        }

        public ClimateRegimeConfig build() {
            return new ClimateRegimeConfig(this);
        }
    }
}
