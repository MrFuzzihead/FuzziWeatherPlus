package com.mrfuzzihead.fuzziweatherplus.api;

/** Immutable public wind sample. Components are in meters per second; bearing is 0 north (+Z), 90 east (+X). */
public final class WindSample {

    public final double windXMps;
    public final double windZMps;
    public final double speedMps;
    public final double bearingDegrees;
    public final boolean localized;

    public WindSample(double windXMps, double windZMps, double speedMps, double bearingDegrees, boolean localized) {
        this.windXMps = sanitize(windXMps);
        this.windZMps = sanitize(windZMps);
        double computedSpeed = Math.hypot(this.windXMps, this.windZMps);
        this.speedMps = Double.isNaN(speedMps) || Double.isInfinite(speedMps) || speedMps < 0.0D ? computedSpeed
            : speedMps;
        this.bearingDegrees = normalizeBearing(bearingDegrees);
        this.localized = localized;
    }

    public static WindSample of(double windXMps, double windZMps, boolean localized) {
        double x = sanitize(windXMps);
        double z = sanitize(windZMps);
        double speed = Math.hypot(x, z);
        double bearing = speed <= 1.0E-9D ? 0.0D : (Math.toDegrees(Math.atan2(x, z)) + 360.0D) % 360.0D;
        return new WindSample(x, z, speed, bearing, localized);
    }

    public static WindSample zero(boolean localized) {
        return new WindSample(0.0D, 0.0D, 0.0D, 0.0D, localized);
    }

    private static double sanitize(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0D;
        return value;
    }

    private static double normalizeBearing(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0D;
        double normalized = value % 360.0D;
        if (normalized < 0.0D) normalized += 360.0D;
        return normalized;
    }
}
