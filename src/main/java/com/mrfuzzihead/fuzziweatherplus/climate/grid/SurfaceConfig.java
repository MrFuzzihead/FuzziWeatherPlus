package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded surface radiation, heat-capacity, evapotranspiration and snow/albedo tuning for M6.2d.
 *
 * <p>
 * All surface physics is opt-in: {@link #defaults()} has {@code enabled=false} so the M6.2c grid behavior and all
 * older runtime tests stay unchanged. Formulas are design-level surface energy balance proxies, not a full radiation
 * transfer or crop/soil model.
 * </p>
 */
public final class SurfaceConfig {

    public final boolean enabled;
    public final double latitudeDegrees;
    public final double axialTiltDegrees;
    public final double solarConstantWm2;
    public final double clearSkyTransmissivity;
    public final double cloudShadingFraction;
    public final double cloudLongwaveReduction;
    public final double longwaveCoolingWm2;
    public final double thermalResponseCPerHourPerWm2;
    public final double landHeatCapacityFactor;
    public final double waterHeatCapacityFactor;
    public final double iceHeatCapacityFactor;
    public final double sensibleFraction;
    public final double latentFraction;
    public final double snowAlbedoMax;
    public final double snowFullDepthMeters;
    public final double snowGainMetersPerSecond;
    public final double snowMeltMetersPerSecond;
    public final double snowMeltTempScaleC;
    public final double moistureGainPerSecond;
    public final double evapotranspirationRatePerHour;
    public final double runoffRatePerHour;
    public final double rootZoneExchangePerHour;
    public final double windBreezeGainMpsPerK;
    public final double fieldCapacity01;
    public final double freezeMoisturePerHour;

    private SurfaceConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.latitudeDegrees = clamp(finiteOrDefault(builder.latitudeDegrees, 35.0D), -90.0D, 90.0D);
        this.axialTiltDegrees = clamp(finiteOrDefault(builder.axialTiltDegrees, 23.44D), 0.0D, 45.0D);
        this.solarConstantWm2 = clamp(finiteOrDefault(builder.solarConstantWm2, 1361.0D), 0.0D, 2000.0D);
        this.clearSkyTransmissivity = clamp(finiteOrDefault(builder.clearSkyTransmissivity, 0.75D), 0.0D, 1.0D);
        this.cloudShadingFraction = clamp(finiteOrDefault(builder.cloudShadingFraction, 0.45D), 0.0D, 1.0D);
        this.cloudLongwaveReduction = clamp(finiteOrDefault(builder.cloudLongwaveReduction, 0.35D), 0.0D, 1.0D);
        this.longwaveCoolingWm2 = clamp(finiteOrDefault(builder.longwaveCoolingWm2, 60.0D), 0.0D, 300.0D);
        this.thermalResponseCPerHourPerWm2 = clamp(
            finiteOrDefault(builder.thermalResponseCPerHourPerWm2, 0.01D),
            0.0D,
            0.1D);
        this.landHeatCapacityFactor = clamp(finiteOrDefault(builder.landHeatCapacityFactor, 1.0D), 0.2D, 10.0D);
        this.waterHeatCapacityFactor = clamp(finiteOrDefault(builder.waterHeatCapacityFactor, 4.0D), 0.2D, 10.0D);
        this.iceHeatCapacityFactor = clamp(finiteOrDefault(builder.iceHeatCapacityFactor, 2.0D), 0.2D, 10.0D);
        this.sensibleFraction = clamp(finiteOrDefault(builder.sensibleFraction, 0.35D), 0.0D, 1.0D);
        double maxLatent = Math.max(0.0D, 1.0D - this.sensibleFraction);
        this.latentFraction = clamp(finiteOrDefault(builder.latentFraction, 0.45D), 0.0D, maxLatent);
        this.snowAlbedoMax = clamp(finiteOrDefault(builder.snowAlbedoMax, 0.80D), 0.0D, 1.0D);
        this.snowFullDepthMeters = clamp(finiteOrDefault(builder.snowFullDepthMeters, 0.20D), 0.01D, 2.0D);
        this.snowGainMetersPerSecond = clamp(finiteOrDefault(builder.snowGainMetersPerSecond, 0.0002D), 0.0D, 0.01D);
        this.snowMeltMetersPerSecond = clamp(finiteOrDefault(builder.snowMeltMetersPerSecond, 0.0001D), 0.0D, 0.01D);
        this.snowMeltTempScaleC = clamp(finiteOrDefault(builder.snowMeltTempScaleC, 8.0D), 1.0D, 30.0D);
        this.moistureGainPerSecond = clamp(finiteOrDefault(builder.moistureGainPerSecond, 0.0005D), 0.0D, 0.01D);
        this.evapotranspirationRatePerHour = clamp(
            finiteOrDefault(builder.evapotranspirationRatePerHour, 0.05D),
            0.0D,
            1.0D);
        this.runoffRatePerHour = clamp(finiteOrDefault(builder.runoffRatePerHour, 0.1D), 0.0D, 2.0D);
        this.rootZoneExchangePerHour = clamp(finiteOrDefault(builder.rootZoneExchangePerHour, 0.05D), 0.0D, 1.0D);
        this.windBreezeGainMpsPerK = clamp(finiteOrDefault(builder.windBreezeGainMpsPerK, 0.5D), 0.0D, 3.0D);
        this.fieldCapacity01 = clamp(finiteOrDefault(builder.fieldCapacity01, 0.85D), 0.1D, 1.0D);
        this.freezeMoisturePerHour = clamp(finiteOrDefault(builder.freezeMoisturePerHour, 0.05D), 0.0D, 1.0D);
    }

    public static SurfaceConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public double heatCapacityFactor(SurfaceType type) {
        if (type == SurfaceType.WATER) return waterHeatCapacityFactor;
        if (type == SurfaceType.ICE) return iceHeatCapacityFactor;
        return landHeatCapacityFactor;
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
        private double latitudeDegrees = 35.0D;
        private double axialTiltDegrees = 23.44D;
        private double solarConstantWm2 = 1361.0D;
        private double clearSkyTransmissivity = 0.75D;
        private double cloudShadingFraction = 0.45D;
        private double cloudLongwaveReduction = 0.35D;
        private double longwaveCoolingWm2 = 60.0D;
        private double thermalResponseCPerHourPerWm2 = 0.01D;
        private double landHeatCapacityFactor = 1.0D;
        private double waterHeatCapacityFactor = 4.0D;
        private double iceHeatCapacityFactor = 2.0D;
        private double sensibleFraction = 0.35D;
        private double latentFraction = 0.45D;
        private double snowAlbedoMax = 0.80D;
        private double snowFullDepthMeters = 0.20D;
        private double snowGainMetersPerSecond = 0.0002D;
        private double snowMeltMetersPerSecond = 0.0001D;
        private double snowMeltTempScaleC = 8.0D;
        private double moistureGainPerSecond = 0.0005D;
        private double evapotranspirationRatePerHour = 0.05D;
        private double runoffRatePerHour = 0.1D;
        private double rootZoneExchangePerHour = 0.05D;
        private double windBreezeGainMpsPerK = 0.5D;
        private double fieldCapacity01 = 0.85D;
        private double freezeMoisturePerHour = 0.05D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder latitudeDegrees(double value) {
            this.latitudeDegrees = value;
            return this;
        }

        public Builder axialTiltDegrees(double value) {
            this.axialTiltDegrees = value;
            return this;
        }

        public Builder solarConstantWm2(double value) {
            this.solarConstantWm2 = value;
            return this;
        }

        public Builder clearSkyTransmissivity(double value) {
            this.clearSkyTransmissivity = value;
            return this;
        }

        public Builder cloudShadingFraction(double value) {
            this.cloudShadingFraction = value;
            return this;
        }

        public Builder cloudLongwaveReduction(double value) {
            this.cloudLongwaveReduction = value;
            return this;
        }

        public Builder longwaveCoolingWm2(double value) {
            this.longwaveCoolingWm2 = value;
            return this;
        }

        public Builder thermalResponseCPerHourPerWm2(double value) {
            this.thermalResponseCPerHourPerWm2 = value;
            return this;
        }

        public Builder landHeatCapacityFactor(double value) {
            this.landHeatCapacityFactor = value;
            return this;
        }

        public Builder waterHeatCapacityFactor(double value) {
            this.waterHeatCapacityFactor = value;
            return this;
        }

        public Builder iceHeatCapacityFactor(double value) {
            this.iceHeatCapacityFactor = value;
            return this;
        }

        public Builder sensibleFraction(double value) {
            this.sensibleFraction = value;
            return this;
        }

        public Builder latentFraction(double value) {
            this.latentFraction = value;
            return this;
        }

        public Builder snowAlbedoMax(double value) {
            this.snowAlbedoMax = value;
            return this;
        }

        public Builder snowFullDepthMeters(double value) {
            this.snowFullDepthMeters = value;
            return this;
        }

        public Builder snowGainMetersPerSecond(double value) {
            this.snowGainMetersPerSecond = value;
            return this;
        }

        public Builder snowMeltMetersPerSecond(double value) {
            this.snowMeltMetersPerSecond = value;
            return this;
        }

        public Builder snowMeltTempScaleC(double value) {
            this.snowMeltTempScaleC = value;
            return this;
        }

        public Builder moistureGainPerSecond(double value) {
            this.moistureGainPerSecond = value;
            return this;
        }

        public Builder evapotranspirationRatePerHour(double value) {
            this.evapotranspirationRatePerHour = value;
            return this;
        }

        public Builder runoffRatePerHour(double value) {
            this.runoffRatePerHour = value;
            return this;
        }

        public Builder rootZoneExchangePerHour(double value) {
            this.rootZoneExchangePerHour = value;
            return this;
        }

        public Builder windBreezeGainMpsPerK(double value) {
            this.windBreezeGainMpsPerK = value;
            return this;
        }

        public Builder fieldCapacity01(double value) {
            this.fieldCapacity01 = value;
            return this;
        }

        public Builder freezeMoisturePerHour(double value) {
            this.freezeMoisturePerHour = value;
            return this;
        }

        public SurfaceConfig build() {
            return new SurfaceConfig(this);
        }
    }
}
