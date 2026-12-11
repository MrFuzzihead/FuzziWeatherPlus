package com.mrfuzzihead.fuzziweatherplus.climate;

/** Additive anomaly from one or more fronts at a point. */
public final class FrontSample {

    public static final FrontSample NONE = new FrontSample(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);

    public final double temperatureOffsetCelsius;
    public final double humidityOffset;
    public final double pressureOffsetHpa;
    public final double lift01;
    public final double windXMps;
    public final double windZMps;

    public FrontSample(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa) {
        this(temperatureOffsetCelsius, humidityOffset, pressureOffsetHpa, 0.0D, 0.0D, 0.0D);
    }

    public FrontSample(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa,
        double lift01) {
        this(temperatureOffsetCelsius, humidityOffset, pressureOffsetHpa, lift01, 0.0D, 0.0D);
    }

    public FrontSample(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa, double lift01,
        double windXMps, double windZMps) {
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
        this.pressureOffsetHpa = pressureOffsetHpa;
        this.lift01 = clamp01(lift01);
        this.windXMps = windXMps;
        this.windZMps = windZMps;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
