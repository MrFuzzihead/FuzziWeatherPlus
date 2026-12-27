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
    public final double anvil01;
    public final double outflow01;
    public final double precipitationEfficiency01;
    public final double hailSizeMm;

    public GridStormInput(long id, double x, double z, double radiusMeters, double precipitation01, double downdraft01,
        double coldPool01) {
        this(id, x, z, radiusMeters, precipitation01, downdraft01, coldPool01, 0.0D, 0.0D, 0.0D, 0.0D);
    }

    public GridStormInput(long id, double x, double z, double radiusMeters, double precipitation01, double downdraft01,
        double coldPool01, double anvil01, double outflow01, double precipitationEfficiency01, double hailSizeMm) {
        this.id = id;
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.radiusMeters = finiteOrZero(radiusMeters);
        this.precipitation01 = clamp01(precipitation01);
        this.downdraft01 = clamp01(downdraft01);
        this.coldPool01 = clamp01(coldPool01);
        this.anvil01 = clamp01(anvil01);
        this.outflow01 = clamp01(outflow01);
        this.precipitationEfficiency01 = clamp01(precipitationEfficiency01);
        this.hailSizeMm = Math.max(0.0D, Math.min(200.0D, finiteOrZero(hailSizeMm)));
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
