package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Optional surface-layer adjustment. It is deliberately scalar and point-based: daytime mixing warms/dries the
 * surface, nighttime cooling stabilizes it, friction reduces wind, and exposed high ground is windier and drier.
 */
public final class BoundaryLayer {

    private final double daytimeHeatingCelsius;
    private final double nighttimeCoolingCelsius;
    private final double windReductionFraction;
    private final double humidityMixingFraction;
    private final double exposedWindBoostPerKm;
    private final double exposedHumidityReductionPerKm;
    private final double exposureReferenceElevationMeters;

    public BoundaryLayer(double daytimeHeatingCelsius, double nighttimeCoolingCelsius, double windReductionFraction,
        double humidityMixingFraction, double exposedWindBoostPerKm, double exposedHumidityReductionPerKm,
        double exposureReferenceElevationMeters) {
        this.daytimeHeatingCelsius = Math.max(0.0D, daytimeHeatingCelsius);
        this.nighttimeCoolingCelsius = Math.max(0.0D, nighttimeCoolingCelsius);
        this.windReductionFraction = clamp01(windReductionFraction);
        this.humidityMixingFraction = clamp01(humidityMixingFraction);
        this.exposedWindBoostPerKm = Math.max(0.0D, exposedWindBoostPerKm);
        this.exposedHumidityReductionPerKm = Math.max(0.0D, exposedHumidityReductionPerKm);
        this.exposureReferenceElevationMeters = exposureReferenceElevationMeters;
    }

    public static BoundaryLayer none() {
        return new BoundaryLayer(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 64.0D);
    }

    public BoundaryLayerSample sample(double temperatureCelsius, double relativeHumidity, double windXMps,
        double windZMps, double dayFraction, double elevationMeters) {
        double solar = Math.max(0.0D, Math.sin(dayFraction * Math.PI * 2.0D));
        double night = Math.max(0.0D, -Math.sin(dayFraction * Math.PI * 2.0D));
        double exposure = clamp01((elevationMeters - exposureReferenceElevationMeters) / 1000.0D);
        double temperature = temperatureCelsius + daytimeHeatingCelsius * solar - nighttimeCoolingCelsius * night;
        double humidity = relativeHumidity + humidityMixingFraction * solar * (0.5D - relativeHumidity);
        humidity -= exposedHumidityReductionPerKm * exposure;
        double windScale = 1.0D - windReductionFraction + exposedWindBoostPerKm * exposure;
        windScale = Math.max(0.0D, windScale);
        return new BoundaryLayerSample(temperature, clamp01(humidity), windXMps * windScale, windZMps * windScale);
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
