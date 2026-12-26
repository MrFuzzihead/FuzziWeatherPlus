package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/** Immutable target point for a cloud-to-ground lightning strike. */
public final class LightningTarget {

    public final double x;
    public final double z;

    public LightningTarget(double x, double z) {
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
    }

    public boolean isFinite() {
        return Double.isFinite(x) && Double.isFinite(z);
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }
}
