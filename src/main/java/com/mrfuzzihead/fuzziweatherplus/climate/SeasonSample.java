package com.mrfuzzihead.fuzziweatherplus.climate;

/** Immutable seasonal anomaly at a world time. */
public final class SeasonSample {

    public final SeasonPhase phase;
    public final double yearFraction;
    public final double temperatureOffsetCelsius;
    public final double humidityOffset;

    public SeasonSample(SeasonPhase phase, double yearFraction, double temperatureOffsetCelsius,
        double humidityOffset) {
        this.phase = phase;
        this.yearFraction = yearFraction;
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
    }
}
