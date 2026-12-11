package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Client-visible lightning flash. The server owns the strike; the client only presents it. */
public final class SyncedLightning {

    public final long stormId;
    public final double x;
    public final double z;
    public final double power;
    public final double timeSeconds;

    public SyncedLightning(long stormId, double x, double z, double power, double timeSeconds) {
        this.stormId = stormId;
        this.x = x;
        this.z = z;
        this.power = Math.max(0.0D, Math.min(1.0D, power));
        this.timeSeconds = timeSeconds;
    }
}
