package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded cloud/moisture microphysics and precipitation coupling tuning for M6.2e.
 *
 * <p>
 * All microphysics is opt-in: {@link #defaults()} has {@code enabled=false}, preserving M2-M6.2d grid behavior and
 * outputs exactly. The model uses bounded bulk hydrometeor proxies (cloud liquid/ice, rain, snow, graupel/hail),
 * first-order process rates, simple fallout/evaporation and a reflectivity proxy. It is not a bin microphysics scheme,
 * cloud-resolving solver or operational radar model.
 * </p>
 */
public final class MicrophysicsConfig {

    public final boolean enabled;
    public final double autoconversionPerSecond;
    public final double autoconversionThreshold;
    public final double accretionPerSecond;
    public final double meltingPerSecond;
    public final double freezingPerSecond;
    public final double rimingPerSecond;
    public final double graupelFraction;
    public final double coldPhaseRangeC;
    public final double fallSpeedRainMps;
    public final double fallSpeedSnowMps;
    public final double fallSpeedGraupelMps;
    public final double evaporationPerSecond;
    public final double evaporationRhThreshold;
    public final double evaporationCoolingCPerFraction;
    public final double evaporationMoisteningGain;
    public final double meltingTempScaleC;
    public final double freezingLevelC;
    public final double snowLevelOffsetMeters;
    public final double reflectivityRainCoeff;
    public final double reflectivitySnowCoeff;
    public final double reflectivityGraupelCoeff;
    public final double maxReflectivityDbz;
    public final double maxHydrometeor01;
    public final double stormSeedFractionPerSecond;
    public final double precipitationEfficiencyCloudScale;

    private MicrophysicsConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.autoconversionPerSecond = clamp(finiteOrDefault(builder.autoconversionPerSecond, 0.02D), 0.0D, 0.2D);
        this.autoconversionThreshold = clamp(finiteOrDefault(builder.autoconversionThreshold, 0.05D), 0.0D, 0.8D);
        this.accretionPerSecond = clamp(finiteOrDefault(builder.accretionPerSecond, 0.03D), 0.0D, 0.5D);
        this.meltingPerSecond = clamp(finiteOrDefault(builder.meltingPerSecond, 0.03D), 0.0D, 0.5D);
        this.freezingPerSecond = clamp(finiteOrDefault(builder.freezingPerSecond, 0.02D), 0.0D, 0.5D);
        this.rimingPerSecond = clamp(finiteOrDefault(builder.rimingPerSecond, 0.02D), 0.0D, 0.3D);
        this.graupelFraction = clamp(finiteOrDefault(builder.graupelFraction, 0.3D), 0.0D, 1.0D);
        this.coldPhaseRangeC = clamp(finiteOrDefault(builder.coldPhaseRangeC, 12.0D), 1.0D, 40.0D);
        this.fallSpeedRainMps = clamp(finiteOrDefault(builder.fallSpeedRainMps, 8.0D), 0.5D, 30.0D);
        this.fallSpeedSnowMps = clamp(finiteOrDefault(builder.fallSpeedSnowMps, 1.5D), 0.1D, 15.0D);
        this.fallSpeedGraupelMps = clamp(finiteOrDefault(builder.fallSpeedGraupelMps, 6.0D), 0.5D, 30.0D);
        this.evaporationPerSecond = clamp(finiteOrDefault(builder.evaporationPerSecond, 0.02D), 0.0D, 0.3D);
        this.evaporationRhThreshold = clamp(finiteOrDefault(builder.evaporationRhThreshold, 0.85D), 0.0D, 1.0D);
        this.evaporationCoolingCPerFraction = clamp(
            finiteOrDefault(builder.evaporationCoolingCPerFraction, 8.0D),
            0.0D,
            40.0D);
        this.evaporationMoisteningGain = clamp(finiteOrDefault(builder.evaporationMoisteningGain, 1.0D), 0.0D, 3.0D);
        this.meltingTempScaleC = clamp(finiteOrDefault(builder.meltingTempScaleC, 8.0D), 1.0D, 40.0D);
        this.freezingLevelC = clamp(finiteOrDefault(builder.freezingLevelC, 0.0D), -10.0D, 10.0D);
        this.snowLevelOffsetMeters = clamp(finiteOrDefault(builder.snowLevelOffsetMeters, 300.0D), 0.0D, 3000.0D);
        this.reflectivityRainCoeff = clamp(finiteOrDefault(builder.reflectivityRainCoeff, 250.0D), 0.0D, 2000.0D);
        this.reflectivitySnowCoeff = clamp(finiteOrDefault(builder.reflectivitySnowCoeff, 80.0D), 0.0D, 2000.0D);
        this.reflectivityGraupelCoeff = clamp(finiteOrDefault(builder.reflectivityGraupelCoeff, 400.0D), 0.0D, 3000.0D);
        this.maxReflectivityDbz = clamp(finiteOrDefault(builder.maxReflectivityDbz, 75.0D), 10.0D, 100.0D);
        this.maxHydrometeor01 = clamp(finiteOrDefault(builder.maxHydrometeor01, 1.0D), 0.1D, 2.0D);
        this.stormSeedFractionPerSecond = clamp(finiteOrDefault(builder.stormSeedFractionPerSecond, 0.05D), 0.0D, 0.5D);
        this.precipitationEfficiencyCloudScale = clamp(
            finiteOrDefault(builder.precipitationEfficiencyCloudScale, 0.1D),
            0.001D,
            10.0D);
    }

    public static MicrophysicsConfig defaults() {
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
        private double autoconversionPerSecond = 0.02D;
        private double autoconversionThreshold = 0.05D;
        private double accretionPerSecond = 0.03D;
        private double meltingPerSecond = 0.03D;
        private double freezingPerSecond = 0.02D;
        private double rimingPerSecond = 0.02D;
        private double graupelFraction = 0.3D;
        private double coldPhaseRangeC = 12.0D;
        private double fallSpeedRainMps = 8.0D;
        private double fallSpeedSnowMps = 1.5D;
        private double fallSpeedGraupelMps = 6.0D;
        private double evaporationPerSecond = 0.02D;
        private double evaporationRhThreshold = 0.85D;
        private double evaporationCoolingCPerFraction = 8.0D;
        private double evaporationMoisteningGain = 1.0D;
        private double meltingTempScaleC = 8.0D;
        private double freezingLevelC = 0.0D;
        private double snowLevelOffsetMeters = 300.0D;
        private double reflectivityRainCoeff = 250.0D;
        private double reflectivitySnowCoeff = 80.0D;
        private double reflectivityGraupelCoeff = 400.0D;
        private double maxReflectivityDbz = 75.0D;
        private double maxHydrometeor01 = 1.0D;
        private double stormSeedFractionPerSecond = 0.05D;
        private double precipitationEfficiencyCloudScale = 0.1D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder autoconversionPerSecond(double value) {
            this.autoconversionPerSecond = value;
            return this;
        }

        public Builder autoconversionThreshold(double value) {
            this.autoconversionThreshold = value;
            return this;
        }

        public Builder accretionPerSecond(double value) {
            this.accretionPerSecond = value;
            return this;
        }

        public Builder meltingPerSecond(double value) {
            this.meltingPerSecond = value;
            return this;
        }

        public Builder freezingPerSecond(double value) {
            this.freezingPerSecond = value;
            return this;
        }

        public Builder rimingPerSecond(double value) {
            this.rimingPerSecond = value;
            return this;
        }

        public Builder graupelFraction(double value) {
            this.graupelFraction = value;
            return this;
        }

        public Builder coldPhaseRangeC(double value) {
            this.coldPhaseRangeC = value;
            return this;
        }

        public Builder fallSpeedRainMps(double value) {
            this.fallSpeedRainMps = value;
            return this;
        }

        public Builder fallSpeedSnowMps(double value) {
            this.fallSpeedSnowMps = value;
            return this;
        }

        public Builder fallSpeedGraupelMps(double value) {
            this.fallSpeedGraupelMps = value;
            return this;
        }

        public Builder evaporationPerSecond(double value) {
            this.evaporationPerSecond = value;
            return this;
        }

        public Builder evaporationRhThreshold(double value) {
            this.evaporationRhThreshold = value;
            return this;
        }

        public Builder evaporationCoolingCPerFraction(double value) {
            this.evaporationCoolingCPerFraction = value;
            return this;
        }

        public Builder evaporationMoisteningGain(double value) {
            this.evaporationMoisteningGain = value;
            return this;
        }

        public Builder meltingTempScaleC(double value) {
            this.meltingTempScaleC = value;
            return this;
        }

        public Builder freezingLevelC(double value) {
            this.freezingLevelC = value;
            return this;
        }

        public Builder snowLevelOffsetMeters(double value) {
            this.snowLevelOffsetMeters = value;
            return this;
        }

        public Builder reflectivityRainCoeff(double value) {
            this.reflectivityRainCoeff = value;
            return this;
        }

        public Builder reflectivitySnowCoeff(double value) {
            this.reflectivitySnowCoeff = value;
            return this;
        }

        public Builder reflectivityGraupelCoeff(double value) {
            this.reflectivityGraupelCoeff = value;
            return this;
        }

        public Builder maxReflectivityDbz(double value) {
            this.maxReflectivityDbz = value;
            return this;
        }

        public Builder maxHydrometeor01(double value) {
            this.maxHydrometeor01 = value;
            return this;
        }

        public Builder stormSeedFractionPerSecond(double value) {
            this.stormSeedFractionPerSecond = value;
            return this;
        }

        public Builder precipitationEfficiencyCloudScale(double value) {
            this.precipitationEfficiencyCloudScale = value;
            return this;
        }

        public MicrophysicsConfig build() {
            return new MicrophysicsConfig(this);
        }
    }
}
