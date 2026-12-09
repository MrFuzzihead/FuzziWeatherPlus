package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * A point sample of the prototype precipitation field.
 *
 * <p>
 * The wind fields are the prototype's storm steering vector, not a complete local wind field; the wind subsystem
 * will add climate/gust/turbulence later. Immutable for clarity in this lab; production sampling will use a reusable
 * mutable buffer to avoid allocations in the per-column and per-particle paths.
 * </p>
 */
public final class FieldSample {

    public static final FieldSample EMPTY = new FieldSample(0.0D, 0.0D, 0.0D, 0.0D, -1L, null, null);

    public final double intensity;
    public final double cloudCover;
    public final double steeringXMps;
    public final double steeringZMps;
    public final long dominantStormId;
    public final StormMode dominantMode;
    public final PrecipitationType precipitationType;

    public FieldSample(double intensity, double cloudCover, double steeringXMps, double steeringZMps,
        long dominantStormId, StormMode dominantMode) {
        this(intensity, cloudCover, steeringXMps, steeringZMps, dominantStormId, dominantMode, PrecipitationType.RAIN);
    }

    public FieldSample(double intensity, double cloudCover, double steeringXMps, double steeringZMps,
        long dominantStormId, StormMode dominantMode, PrecipitationType precipitationType) {
        this.intensity = clamp(intensity);
        this.cloudCover = clamp(cloudCover);
        this.steeringXMps = steeringXMps;
        this.steeringZMps = steeringZMps;
        this.dominantStormId = dominantStormId;
        this.dominantMode = dominantMode;
        this.precipitationType = precipitationType;
    }

    public boolean precipitating() {
        return intensity >= WeatherField.PRECIPITATION_THRESHOLD;
    }

    private static double clamp(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
