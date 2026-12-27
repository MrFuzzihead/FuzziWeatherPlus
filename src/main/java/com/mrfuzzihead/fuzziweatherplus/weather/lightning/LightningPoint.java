package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/**
 * One point of a deterministic lightning channel. Horizontal coordinates are world blocks; {@code altitude01} is
 * normalized vertical position ({@code 0} at cloud base, {@code 1} at cloud top for cloud flashes or at ground
 * impact for cloud-to-ground strikes).
 */
public final class LightningPoint {

    public final double x;
    public final double z;
    public final double altitude01;

    public LightningPoint(double x, double z, double altitude01) {
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.altitude01 = clamp01(altitude01);
    }

    public LightningPoint(double x, double z) {
        this(x, z, 0.0D);
    }

    public boolean isFinite() {
        return Double.isFinite(x) && Double.isFinite(z) && Double.isFinite(altitude01);
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0D;
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }
}
