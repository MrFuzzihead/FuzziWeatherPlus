package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Opt-in bounded deterministic storm-track climatology envelope tuning for M6.3c. Disabled by default. This is a
 * design-level deterministic proxy driven by seed, time and configured seasonal/regime cycles; it uses no
 * observational storm-track data or NWP and claims no calibrated operational skill.
 */
public final class StormClimatologyConfig {

    public final boolean enabled;
    public final double seasonPeriodDays;
    public final double regimePeriodDays;
    public final double baseSpawnIntervalSeconds;
    public final double seasonalSpawnModulation;
    public final double regimeSpawnModulation;
    public final double singleShare;
    public final double multicellShare;
    public final double squallShare;
    public final double bowShare;
    public final double mcsShare;
    public final double supercellShare;
    public final double lpShare;
    public final double hpShare;
    public final double baseIntensity01;
    public final double seasonalIntensityModulation;
    public final double baseHailPropensity01;
    public final double baseTornadoPropensity01;
    public final double seasonalPropensityModulation;
    public final double regimePropensityModulation;
    public final double preferredMotionBearingDegrees;
    public final double preferredMotionSpeedMps;
    public final double motionSpreadDegrees;

    private StormClimatologyConfig(Builder b) {
        this.enabled = b.enabled;
        this.seasonPeriodDays = clamp(finite(b.seasonPeriodDays, 90.0D), 7.0D, 365.0D);
        this.regimePeriodDays = clamp(finite(b.regimePeriodDays, 14.0D), 1.0D, 120.0D);
        this.baseSpawnIntervalSeconds = clamp(finite(b.baseSpawnIntervalSeconds, 300.0D), 30.0D, 3600.0D);
        this.seasonalSpawnModulation = clamp(finite(b.seasonalSpawnModulation, 0.35D), 0.0D, 0.9D);
        this.regimeSpawnModulation = clamp(finite(b.regimeSpawnModulation, 0.25D), 0.0D, 0.9D);
        this.singleShare = clamp(finite(b.singleShare, 0.10D), 0.0D, 1.0D);
        this.multicellShare = clamp(finite(b.multicellShare, 0.25D), 0.0D, 1.0D);
        this.squallShare = clamp(finite(b.squallShare, 0.15D), 0.0D, 1.0D);
        this.bowShare = clamp(finite(b.bowShare, 0.15D), 0.0D, 1.0D);
        this.mcsShare = clamp(finite(b.mcsShare, 0.10D), 0.0D, 1.0D);
        this.supercellShare = clamp(finite(b.supercellShare, 0.25D), 0.0D, 1.0D);
        this.lpShare = clamp(finite(b.lpShare, 0.30D), 0.0D, 0.95D);
        this.hpShare = clamp(finite(b.hpShare, 0.35D), 0.0D, 0.95D);
        this.baseIntensity01 = clamp(finite(b.baseIntensity01, 0.65D), 0.0D, 1.0D);
        this.seasonalIntensityModulation = clamp(finite(b.seasonalIntensityModulation, 0.15D), 0.0D, 0.5D);
        this.baseHailPropensity01 = clamp(finite(b.baseHailPropensity01, 0.50D), 0.0D, 1.0D);
        this.baseTornadoPropensity01 = clamp(finite(b.baseTornadoPropensity01, 0.40D), 0.0D, 1.0D);
        this.seasonalPropensityModulation = clamp(finite(b.seasonalPropensityModulation, 0.20D), 0.0D, 0.5D);
        this.regimePropensityModulation = clamp(finite(b.regimePropensityModulation, 0.15D), 0.0D, 0.5D);
        this.preferredMotionBearingDegrees = normalizeBearing(finite(b.preferredMotionBearingDegrees, 70.0D));
        this.preferredMotionSpeedMps = clamp(finite(b.preferredMotionSpeedMps, 10.0D), 0.0D, 40.0D);
        this.motionSpreadDegrees = clamp(finite(b.motionSpreadDegrees, 40.0D), 0.0D, 180.0D);
    }

    public static StormClimatologyConfig defaults() {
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

    private static double normalizeBearing(double degrees) {
        double value = degrees % 360.0D;
        if (value < 0.0D) value += 360.0D;
        return value;
    }

    public static final class Builder {

        private boolean enabled;
        private double seasonPeriodDays = 90.0D;
        private double regimePeriodDays = 14.0D;
        private double baseSpawnIntervalSeconds = 300.0D;
        private double seasonalSpawnModulation = 0.35D;
        private double regimeSpawnModulation = 0.25D;
        private double singleShare = 0.10D;
        private double multicellShare = 0.25D;
        private double squallShare = 0.15D;
        private double bowShare = 0.15D;
        private double mcsShare = 0.10D;
        private double supercellShare = 0.25D;
        private double lpShare = 0.30D;
        private double hpShare = 0.35D;
        private double baseIntensity01 = 0.65D;
        private double seasonalIntensityModulation = 0.15D;
        private double baseHailPropensity01 = 0.50D;
        private double baseTornadoPropensity01 = 0.40D;
        private double seasonalPropensityModulation = 0.20D;
        private double regimePropensityModulation = 0.15D;
        private double preferredMotionBearingDegrees = 70.0D;
        private double preferredMotionSpeedMps = 10.0D;
        private double motionSpreadDegrees = 40.0D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder seasonPeriodDays(double v) {
            this.seasonPeriodDays = v;
            return this;
        }

        public Builder regimePeriodDays(double v) {
            this.regimePeriodDays = v;
            return this;
        }

        public Builder baseSpawnIntervalSeconds(double v) {
            this.baseSpawnIntervalSeconds = v;
            return this;
        }

        public Builder seasonalSpawnModulation(double v) {
            this.seasonalSpawnModulation = v;
            return this;
        }

        public Builder regimeSpawnModulation(double v) {
            this.regimeSpawnModulation = v;
            return this;
        }

        public Builder singleShare(double v) {
            this.singleShare = v;
            return this;
        }

        public Builder multicellShare(double v) {
            this.multicellShare = v;
            return this;
        }

        public Builder squallShare(double v) {
            this.squallShare = v;
            return this;
        }

        public Builder bowShare(double v) {
            this.bowShare = v;
            return this;
        }

        public Builder mcsShare(double v) {
            this.mcsShare = v;
            return this;
        }

        public Builder supercellShare(double v) {
            this.supercellShare = v;
            return this;
        }

        public Builder lpShare(double v) {
            this.lpShare = v;
            return this;
        }

        public Builder hpShare(double v) {
            this.hpShare = v;
            return this;
        }

        public Builder baseIntensity01(double v) {
            this.baseIntensity01 = v;
            return this;
        }

        public Builder seasonalIntensityModulation(double v) {
            this.seasonalIntensityModulation = v;
            return this;
        }

        public Builder baseHailPropensity01(double v) {
            this.baseHailPropensity01 = v;
            return this;
        }

        public Builder baseTornadoPropensity01(double v) {
            this.baseTornadoPropensity01 = v;
            return this;
        }

        public Builder seasonalPropensityModulation(double v) {
            this.seasonalPropensityModulation = v;
            return this;
        }

        public Builder regimePropensityModulation(double v) {
            this.regimePropensityModulation = v;
            return this;
        }

        public Builder preferredMotionBearingDegrees(double v) {
            this.preferredMotionBearingDegrees = v;
            return this;
        }

        public Builder preferredMotionSpeedMps(double v) {
            this.preferredMotionSpeedMps = v;
            return this;
        }

        public Builder motionSpreadDegrees(double v) {
            this.motionSpreadDegrees = v;
            return this;
        }

        public StormClimatologyConfig build() {
            return new StormClimatologyConfig(this);
        }
    }
}
