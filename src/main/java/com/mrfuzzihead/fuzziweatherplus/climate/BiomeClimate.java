package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Minecraft-independent baseline climate at a position. Values are deliberately normalised here; the provider
 * converts them into the physical temperature/humidity sample used by the simulation.
 */
public final class BiomeClimate {

    public final double normalizedTemperature;
    public final double relativeHumidity;
    public final double elevationMeters;

    public BiomeClimate(double normalizedTemperature, double relativeHumidity, double elevationMeters) {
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
