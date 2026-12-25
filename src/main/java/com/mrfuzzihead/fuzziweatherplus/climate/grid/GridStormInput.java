package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Immutable storm-to-grid feedback input. It carries only bounded physical proxies so the climate grid stays
 * independent of the weather-simulation package.
 */
public final class GridStormInput {

    public final long id;
    public final double x;
    public final double z;
    public final double radiusMeters;
    public final double precipitation01;
    public final double downdraft01;
    public final double coldPool01;

    public GridStormInput(long id, double x, double z, double radiusMeters, double precipitation01, double downdraft01,
        double coldPool01) {
        this.id = id;
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.radiusMeters = finiteOrZero(radiusMeters);
        this.precipitation01 = clamp01(precipitation01);
        this.downdraft01 = clamp01(downdraft01);
        this.coldPool01 = clamp01(coldPool01);
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
