package com.mrfuzzihead.fuzziweatherplus.climate;

/** Additive anomaly from one or more fronts at a point. */
public final class FrontSample {

    public static final FrontSample NONE = new FrontSample(0.0D, 0.0D, 0.0D);

    public final double temperatureOffsetCelsius;
    public final double humidityOffset;
    public final double pressureOffsetHpa;

    public FrontSample(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa) {
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
        this.pressureOffsetHpa = pressureOffsetHpa;
    }
}
