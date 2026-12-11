package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Advanced tuning schema for the pure climate/weather core. These are intentionally grouped by component rather
 * than exposed as a flat wall of numbers. The Forge "advanced" category will map to these later; defaults should be
 * left alone unless the pack author is deliberately changing the model.
 */
public final class ClimateTuning {

    public final Storm storm;
    public final Front front;
    public final Pressure pressure;
    public final Moisture moisture;

    public ClimateTuning(Storm storm, Front front, Pressure pressure, Moisture moisture) {
        this.storm = storm;
        this.front = front;
        this.pressure = pressure;
        this.moisture = moisture;
    }

    public static ClimateTuning defaults() {
        return new ClimateTuning(Storm.defaults(), Front.defaults(), Pressure.defaults(), Moisture.defaults());
    }

    public static final class Storm {

        public final double instabilitySpawnBias;
        public final double instabilityMaturityWeight;
        public final double entrainmentFractionPerKm;
        public final double singleMaxCapeJPerKg;
        public final double multicellMinCapeJPerKg;
        public final double multicellMinShearMps;
        public final double supercellMinCapeJPerKg;
        public final double supercellMinShearMps;
        public final double coldPoolTemperaturePerIntensity;
        public final double coldPoolRadiusFraction;
        public final double coldPoolHumidityPerMoisture;
        public final double coldPoolPressureHpa;
        public final double outflowCutoffMoisturePerSecond;
        public final double outflowCollapseThreshold01;
        public final double outflowCollapseSeconds;

        public Storm(double instabilitySpawnBias, double instabilityMaturityWeight, double entrainmentFractionPerKm,
            double singleMaxCapeJPerKg, double multicellMinCapeJPerKg, double multicellMinShearMps,
            double supercellMinCapeJPerKg, double supercellMinShearMps, double coldPoolTemperaturePerIntensity,
            double coldPoolRadiusFraction, double coldPoolHumidityPerMoisture, double coldPoolPressureHpa,
            double outflowCutoffMoisturePerSecond, double outflowCollapseThreshold01, double outflowCollapseSeconds) {
            this.instabilitySpawnBias = instabilitySpawnBias;
            this.instabilityMaturityWeight = instabilityMaturityWeight;
            this.entrainmentFractionPerKm = entrainmentFractionPerKm;
            this.singleMaxCapeJPerKg = singleMaxCapeJPerKg;
            this.multicellMinCapeJPerKg = multicellMinCapeJPerKg;
            this.multicellMinShearMps = multicellMinShearMps;
            this.supercellMinCapeJPerKg = supercellMinCapeJPerKg;
            this.supercellMinShearMps = supercellMinShearMps;
            this.coldPoolTemperaturePerIntensity = coldPoolTemperaturePerIntensity;
            this.coldPoolRadiusFraction = coldPoolRadiusFraction;
            this.coldPoolHumidityPerMoisture = coldPoolHumidityPerMoisture;
            this.coldPoolPressureHpa = coldPoolPressureHpa;
            this.outflowCutoffMoisturePerSecond = outflowCutoffMoisturePerSecond;
            this.outflowCollapseThreshold01 = outflowCollapseThreshold01;
            this.outflowCollapseSeconds = outflowCollapseSeconds;
        }

        public static Storm defaults() {
            return new Storm(
                0.25D,
                0.50D,
                0.05D,
                500.0D,
                700.0D,
                15.0D,
                1200.0D,
                20.0D,
                -6.0D,
                1.25D,
                0.08D,
                1.5D,
                0.12D,
                0.5D,
                90.0D);
        }
    }

    public static final class Front {

        public final double defaultWidthMeters;
        public final double maxPairDistanceMeters;
        public final double occlusionDistanceMeters;
        public final double gustFrontWidthMeters;
        public final double gustFrontTemperatureFraction;
        public final double gustFrontHumidityFraction;
        public final double gustFrontPressureFraction;
        public final double gustFrontLiftFraction;
        public final double gustFrontWindMps;

        public Front(double defaultWidthMeters, double maxPairDistanceMeters, double occlusionDistanceMeters,
            double gustFrontWidthMeters, double gustFrontTemperatureFraction, double gustFrontHumidityFraction,
            double gustFrontPressureFraction, double gustFrontLiftFraction, double gustFrontWindMps) {
            this.defaultWidthMeters = defaultWidthMeters;
            this.maxPairDistanceMeters = maxPairDistanceMeters;
            this.occlusionDistanceMeters = occlusionDistanceMeters;
            this.gustFrontWidthMeters = gustFrontWidthMeters;
            this.gustFrontTemperatureFraction = gustFrontTemperatureFraction;
            this.gustFrontHumidityFraction = gustFrontHumidityFraction;
            this.gustFrontPressureFraction = gustFrontPressureFraction;
            this.gustFrontLiftFraction = gustFrontLiftFraction;
            this.gustFrontWindMps = gustFrontWindMps;
        }

        public static Front defaults() {
            return new Front(50.0D, 700.0D, 100.0D, 48.0D, 0.35D, 0.35D, 0.5D, 0.8D, 12.0D);
        }
    }

    public static final class Pressure {

        public final double sampleStepMeters;
        public final double coriolisParameter;
        public final double airDensityKgPerM3;
        public final double maxWindMps;
        public final double jetUpperWeight;
        public final double lowPressureJetBoost;

        public Pressure(double sampleStepMeters, double coriolisParameter, double airDensityKgPerM3, double maxWindMps,
            double jetUpperWeight, double lowPressureJetBoost) {
            this.sampleStepMeters = sampleStepMeters;
            this.coriolisParameter = coriolisParameter;
            this.airDensityKgPerM3 = airDensityKgPerM3;
            this.maxWindMps = maxWindMps;
            this.jetUpperWeight = jetUpperWeight;
            this.lowPressureJetBoost = lowPressureJetBoost;
        }

        public static Pressure defaults() {
            return new Pressure(32.0D, 1.0E-4D, 1.2D, 40.0D, 0.5D, 1.0D);
        }
    }

    public static final class Moisture {

        public final double gridCellSizeMeters;
        public final double maxStepSeconds;
        public final double sourceRelaxationSeconds;

        public Moisture(double gridCellSizeMeters, double maxStepSeconds, double sourceRelaxationSeconds) {
            this.gridCellSizeMeters = gridCellSizeMeters;
            this.maxStepSeconds = maxStepSeconds;
            this.sourceRelaxationSeconds = sourceRelaxationSeconds;
        }

        public static Moisture defaults() {
            return new Moisture(128.0D, 5.0D, 600.0D);
        }
    }
}
