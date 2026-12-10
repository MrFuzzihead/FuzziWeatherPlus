package com.mrfuzzihead.fuzziweatherplus.climate;

/** Immutable point climate sample. SI units are used at this boundary. */
public final class ClimateSample {

    public final double temperatureCelsius;
    public final double normalizedTemperature;
    public final double relativeHumidity;
    public final double elevationMeters;

    public ClimateSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double elevationMeters) {
        this.temperatureCelsius = temperatureCelsius;
        this.normalizedTemperature = clamp(normalizedTemperature);
        this.relativeHumidity = clamp(relativeHumidity);
        this.elevationMeters = elevationMeters;
    }

    private static double clamp(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
