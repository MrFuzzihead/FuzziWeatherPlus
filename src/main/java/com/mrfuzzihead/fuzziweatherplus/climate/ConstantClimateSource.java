package com.mrfuzzihead.fuzziweatherplus.climate;

/** Uniform source for tests and diagnostics. */
public final class ConstantClimateSource implements ClimateSource {

    private final BiomeClimate climate;

    public ConstantClimateSource(double normalizedTemperature, double relativeHumidity, double elevationMeters) {
        this.climate = new BiomeClimate(normalizedTemperature, relativeHumidity, elevationMeters);
    }

    @Override
    public BiomeClimate sample(double x, double z) {
        return climate;
    }
}
