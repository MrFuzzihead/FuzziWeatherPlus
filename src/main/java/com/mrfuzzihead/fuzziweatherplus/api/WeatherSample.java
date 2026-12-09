package com.mrfuzzihead.fuzziweatherplus.api;

/**
 * Immutable weather sample at a position.
 */
public final class WeatherSample {

    public final boolean raining;
    public final boolean thundering;
    public final float rainStrength;
    public final float thunderStrength;
    /** True when the sample came from the localized weather system rather than a global fallback. */
    public final boolean localized;

    public WeatherSample(boolean raining, boolean thundering, float rainStrength, float thunderStrength,
        boolean localized) {
        this.raining = raining;
        this.thundering = thundering;
        this.rainStrength = rainStrength;
        this.thunderStrength = thunderStrength;
        this.localized = localized;
    }
}
