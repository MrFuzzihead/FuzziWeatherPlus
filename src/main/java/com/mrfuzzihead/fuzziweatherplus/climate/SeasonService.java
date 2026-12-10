package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Pure seasonal service. It combines a {@link SeasonClock} with temperature/humidity amplitudes and a hemisphere
 * option. It is a hook for a real calendar later, not a SereneSeasons adapter.
 */
public final class SeasonService {

    private final SeasonClock clock;
    private final double temperatureAmplitudeCelsius;
    private final double humidityAmplitude;
    private final boolean southernHemisphere;

    public SeasonService(SeasonClock clock, double temperatureAmplitudeCelsius, double humidityAmplitude,
        boolean southernHemisphere) {
        if (clock == null) throw new IllegalArgumentException("clock");
        this.clock = clock;
        this.temperatureAmplitudeCelsius = Math.max(0.0D, temperatureAmplitudeCelsius);
        this.humidityAmplitude = Math.max(0.0D, humidityAmplitude);
        this.southernHemisphere = southernHemisphere;
    }

    public SeasonSample sample(long worldTimeTicks) {
        double year = clock.yearFraction(worldTimeTicks);
        double shifted = (year + (southernHemisphere ? 0.5D : 0.0D)) % 1.0D;
        if (shifted < 0.0D) shifted += 1.0D;
        int phaseIndex = (int) Math.floor(shifted * 4.0D) % 4;
        double temperature = temperatureAmplitudeCelsius * Math.sin(shifted * Math.PI * 2.0D);
        double humidity = humidityAmplitude * Math.sin((shifted + 0.25D) * Math.PI * 2.0D);
        return new SeasonSample(SeasonPhase.values()[phaseIndex], year, temperature, humidity);
    }

    public SeasonClock clock() {
        return clock;
    }

    public boolean southernHemisphere() {
        return southernHemisphere;
    }
}
