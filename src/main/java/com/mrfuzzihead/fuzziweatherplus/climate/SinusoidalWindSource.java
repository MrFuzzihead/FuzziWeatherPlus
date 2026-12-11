package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Temporary wind model retained from the first weather lab. It is not a jet-stream model; it exists so the climate
 * provider can be wired without pretending the final wind system exists.
 */
public final class SinusoidalWindSource implements WindSource {

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return 6.0D + 3.0D * Math.sin((x + z) / 1200.0D + timeSeconds / 600.0D);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return 2.0D + 2.0D * Math.cos((x - z) / 900.0D + timeSeconds / 750.0D);
    }
}
