package com.mrfuzzihead.fuzziweatherplus.climate;

/** Air-mass anomaly at a point. Offsets are additive to the baseline climate. */
public final class AirMassSample {

    public static final AirMassSample NONE = new AirMassSample(0.0D, 0.0D, 0.0D, 0.0D);

    public final double temperatureOffsetCelsius;
    public final double humidityOffset;
    public final double pressureOffsetHpa;
    public final double influence;

    public AirMassSample(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa,
        double influence) {
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
        this.pressureOffsetHpa = pressureOffsetHpa;
        this.influence = influence;
    }
}
