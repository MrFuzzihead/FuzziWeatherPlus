package com.mrfuzzihead.fuzziweatherplus.climate;

/** One level in a simple atmospheric sounding. */
public final class AtmosphericLevel {

    public final double heightMeters;
    public final double temperatureCelsius;
    public final double dewPointCelsius;
    public final double pressureHpa;
    public final double windXMps;
    public final double windZMps;

    public AtmosphericLevel(double heightMeters, double temperatureCelsius, double dewPointCelsius, double pressureHpa,
        double windXMps, double windZMps) {
        this.heightMeters = heightMeters;
        this.temperatureCelsius = temperatureCelsius;
        this.dewPointCelsius = dewPointCelsius;
        this.pressureHpa = pressureHpa;
        this.windXMps = windXMps;
        this.windZMps = windZMps;
    }
}
