package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Bounded tuning for the opt-in M6.3b coupled synoptic/baroclinic dynamics model.
 *
 * <p>
 * Disabled by default so legacy analytic synoptic behavior is byte-for-byte preserved. When enabled the model
 * couples existing jet, air-mass, front and pressure-system fields through bounded thermal advection, pressure
 * tendency, thermal-wind/front feedback and a deterministic cyclone growth/occlusion/dissipation lifecycle. All
 * values are finite and clamped to safe ranges; this is a design-level baroclinic proxy, not a primitive-equation
 * solver.
 * </p>
 */
public final class SynopticDynamicsConfig {

    public final boolean enabled;
    public final double pressureTendencyHpaPerSecond;
    public final double maxPressureChangeHpaPerStep;
    public final double maxPeakDeltaMagnitudeHpa;
    public final double thermalWindCoupling;
    public final double maxThermalWindMps;
    public final double frontogenesisGainPerSecond;
    public final double cycloneGrowthGainPerSecond;
    public final double cycloneDecayGainPerSecond;
    public final double occlusionGainPerSecond;
    public final double occlusionThreshold01;
    public final double occludedDecayGainPerSecond;
    public final double dissipationRatePerSecond;
    public final double airMassExchangeGainPerSecond;
    public final double maxAirMassTemperatureOffsetC;
    public final double maxAirMassHumidityOffset01;
    public final double maxAirMassPressureOffsetHpa;
    public final double jetCouplingGain;
    public final double initialLowStrength01;
    public final double initialHighStrength01;

    private SynopticDynamicsConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.pressureTendencyHpaPerSecond = clamp(
            finiteOrDefault(builder.pressureTendencyHpaPerSecond, 0.0025D),
            0.0D,
            0.05D);
        this.maxPressureChangeHpaPerStep = clamp(
            finiteOrDefault(builder.maxPressureChangeHpaPerStep, 1.5D),
            0.0D,
            20.0D);
        this.maxPeakDeltaMagnitudeHpa = clamp(finiteOrDefault(builder.maxPeakDeltaMagnitudeHpa, 140.0D), 10.0D, 300.0D);
        this.thermalWindCoupling = clamp(finiteOrDefault(builder.thermalWindCoupling, 0.25D), 0.0D, 1.0D);
        this.maxThermalWindMps = clamp(finiteOrDefault(builder.maxThermalWindMps, 20.0D), 0.0D, 80.0D);
        this.frontogenesisGainPerSecond = clamp(
            finiteOrDefault(builder.frontogenesisGainPerSecond, 0.0015D),
            0.0D,
            0.05D);
        this.cycloneGrowthGainPerSecond = clamp(
            finiteOrDefault(builder.cycloneGrowthGainPerSecond, 0.0025D),
            0.0D,
            0.05D);
        this.cycloneDecayGainPerSecond = clamp(
            finiteOrDefault(builder.cycloneDecayGainPerSecond, 0.0005D),
            0.0D,
            0.05D);
        this.occlusionGainPerSecond = clamp(finiteOrDefault(builder.occlusionGainPerSecond, 0.0012D), 0.0D, 0.05D);
        this.occlusionThreshold01 = clamp(finiteOrDefault(builder.occlusionThreshold01, 0.65D), 0.2D, 0.95D);
        this.occludedDecayGainPerSecond = clamp(
            finiteOrDefault(builder.occludedDecayGainPerSecond, 0.003D),
            0.0D,
            0.05D);
        this.dissipationRatePerSecond = clamp(finiteOrDefault(builder.dissipationRatePerSecond, 0.002D), 0.0D, 0.05D);
        this.airMassExchangeGainPerSecond = clamp(
            finiteOrDefault(builder.airMassExchangeGainPerSecond, 0.0008D),
            0.0D,
            0.05D);
        this.maxAirMassTemperatureOffsetC = clamp(
            finiteOrDefault(builder.maxAirMassTemperatureOffsetC, 18.0D),
            5.0D,
            40.0D);
        this.maxAirMassHumidityOffset01 = clamp(finiteOrDefault(builder.maxAirMassHumidityOffset01, 0.4D), 0.05D, 1.0D);
        this.maxAirMassPressureOffsetHpa = clamp(
            finiteOrDefault(builder.maxAirMassPressureOffsetHpa, 25.0D),
            5.0D,
            100.0D);
        this.jetCouplingGain = clamp(finiteOrDefault(builder.jetCouplingGain, 0.5D), 0.0D, 2.0D);
        this.initialLowStrength01 = clamp(finiteOrDefault(builder.initialLowStrength01, 0.35D), 0.05D, 1.0D);
        this.initialHighStrength01 = clamp(finiteOrDefault(builder.initialHighStrength01, 0.20D), 0.05D, 1.0D);
    }

    public static SynopticDynamicsConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    public static final class Builder {

        private boolean enabled;
        private double pressureTendencyHpaPerSecond = 0.0025D;
        private double maxPressureChangeHpaPerStep = 1.5D;
        private double maxPeakDeltaMagnitudeHpa = 140.0D;
        private double thermalWindCoupling = 0.25D;
        private double maxThermalWindMps = 20.0D;
        private double frontogenesisGainPerSecond = 0.0015D;
        private double cycloneGrowthGainPerSecond = 0.0025D;
        private double cycloneDecayGainPerSecond = 0.0005D;
        private double occlusionGainPerSecond = 0.0012D;
        private double occlusionThreshold01 = 0.65D;
        private double occludedDecayGainPerSecond = 0.003D;
        private double dissipationRatePerSecond = 0.002D;
        private double airMassExchangeGainPerSecond = 0.0008D;
        private double maxAirMassTemperatureOffsetC = 18.0D;
        private double maxAirMassHumidityOffset01 = 0.4D;
        private double maxAirMassPressureOffsetHpa = 25.0D;
        private double jetCouplingGain = 0.5D;
        private double initialLowStrength01 = 0.35D;
        private double initialHighStrength01 = 0.20D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder pressureTendencyHpaPerSecond(double value) {
            this.pressureTendencyHpaPerSecond = value;
            return this;
        }

        public Builder maxPressureChangeHpaPerStep(double value) {
            this.maxPressureChangeHpaPerStep = value;
            return this;
        }

        public Builder maxPeakDeltaMagnitudeHpa(double value) {
            this.maxPeakDeltaMagnitudeHpa = value;
            return this;
        }

        public Builder thermalWindCoupling(double value) {
            this.thermalWindCoupling = value;
            return this;
        }

        public Builder maxThermalWindMps(double value) {
            this.maxThermalWindMps = value;
            return this;
        }

        public Builder frontogenesisGainPerSecond(double value) {
            this.frontogenesisGainPerSecond = value;
            return this;
        }

        public Builder cycloneGrowthGainPerSecond(double value) {
            this.cycloneGrowthGainPerSecond = value;
            return this;
        }

        public Builder cycloneDecayGainPerSecond(double value) {
            this.cycloneDecayGainPerSecond = value;
            return this;
        }

        public Builder occlusionGainPerSecond(double value) {
            this.occlusionGainPerSecond = value;
            return this;
        }

        public Builder occlusionThreshold01(double value) {
            this.occlusionThreshold01 = value;
            return this;
        }

        public Builder occludedDecayGainPerSecond(double value) {
            this.occludedDecayGainPerSecond = value;
            return this;
        }

        public Builder dissipationRatePerSecond(double value) {
            this.dissipationRatePerSecond = value;
            return this;
        }

        public Builder airMassExchangeGainPerSecond(double value) {
            this.airMassExchangeGainPerSecond = value;
            return this;
        }

        public Builder maxAirMassTemperatureOffsetC(double value) {
            this.maxAirMassTemperatureOffsetC = value;
            return this;
        }

        public Builder maxAirMassHumidityOffset01(double value) {
            this.maxAirMassHumidityOffset01 = value;
            return this;
        }

        public Builder maxAirMassPressureOffsetHpa(double value) {
            this.maxAirMassPressureOffsetHpa = value;
            return this;
        }

        public Builder jetCouplingGain(double value) {
            this.jetCouplingGain = value;
            return this;
        }

        public Builder initialLowStrength01(double value) {
            this.initialLowStrength01 = value;
            return this;
        }

        public Builder initialHighStrength01(double value) {
            this.initialHighStrength01 = value;
            return this;
        }

        public SynopticDynamicsConfig build() {
            return new SynopticDynamicsConfig(this);
        }
    }
}
