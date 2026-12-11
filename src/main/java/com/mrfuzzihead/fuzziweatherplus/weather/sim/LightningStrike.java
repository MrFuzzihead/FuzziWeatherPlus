package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** A server-authoritative lightning event, kept only long enough for client flash/thunder presentation. */
public final class LightningStrike {

    private static final double VISIBLE_SECONDS = 3.0D;

    public final long stormId;
    public final double x;
    public final double z;
    public final double timeSeconds;
    public final double power;

    public LightningStrike(long stormId, double x, double z, double timeSeconds, double power) {
        this.stormId = stormId;
        this.x = x;
        this.z = z;
        this.timeSeconds = timeSeconds;
        this.power = Math.max(0.0D, Math.min(1.0D, power));
    }

    public boolean isVisibleAt(double nowSeconds) {
        return nowSeconds - timeSeconds <= VISIBLE_SECONDS;
    }

    public double ageSeconds(double nowSeconds) {
        return Math.max(0.0D, nowSeconds - timeSeconds);
    }
}
