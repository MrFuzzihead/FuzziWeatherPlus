package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** A headless stand-in for a player/interest point. */
public final class WeatherObserver {

    public final double x;
    public final double z;

    public WeatherObserver(double x, double z) {
        if (Double.isNaN(x) || Double.isInfinite(x) || Double.isNaN(z) || Double.isInfinite(z)) {
            throw new IllegalArgumentException("observer position must be finite");
        }
        this.x = x;
        this.z = z;
    }
}
