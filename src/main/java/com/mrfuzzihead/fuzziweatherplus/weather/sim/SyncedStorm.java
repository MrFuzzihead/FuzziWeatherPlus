package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Client-visible storm state; intentionally much smaller than the server Storm. */
public final class SyncedStorm {

    public final long id;
    public final double x;
    public final double z;
    public final double radius;
    public final float intensity;
    public final PrecipitationType precipitationType;

    public SyncedStorm(long id, double x, double z, double radius, float intensity) {
        this(id, x, z, radius, intensity, PrecipitationType.RAIN);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity,
        PrecipitationType precipitationType) {
        this.id = id;
        this.x = x;
        this.z = z;
        this.radius = radius;
        this.intensity = intensity;
        this.precipitationType = precipitationType == null ? PrecipitationType.RAIN : precipitationType;
    }
}
