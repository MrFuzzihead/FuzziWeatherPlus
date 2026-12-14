package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Pure visibility and size rules for a distant precipitation shaft. The renderer uses the same rules on the client;
 * this class keeps the thresholds testable without any Minecraft dependency.
 */
public final class PrecipitationShaftGeometry {

    public static final double MAX_VISIBLE_DISTANCE = 700.0D;
    public static final double MIN_INTENSITY = 0.05D;
    public static final double CLOUD_BASE_OFFSET = 72.0D;
    public static final double MIN_CLOUD_BASE_Y = 80.0D;

    private PrecipitationShaftGeometry() {}

    public static boolean isVisible(SyncedStorm storm, double viewX, double viewZ) {
        if (storm == null || !finite(storm.x) || !finite(storm.z) || !finite(storm.radius) || !finite(storm.intensity))
            return false;
        if (storm.radius <= 0.0D || storm.intensity < MIN_INTENSITY) return false;
        // The local rain/snow quads own the inside of the storm. A distant shaft is only useful from outside it.
        if (storm.distanceTo(viewX, viewZ) <= storm.radius + 16.0D) return false;
        double dx = storm.x - viewX;
        double dz = storm.z - viewZ;
        return dx * dx + dz * dz <= MAX_VISIBLE_DISTANCE * MAX_VISIBLE_DISTANCE;
    }

    public static double width(SyncedStorm storm) {
        if (storm == null || !finite(storm.radius)) return 0.0D;
        return Math.max(6.0D, Math.min(40.0D, Math.max(0.0D, storm.radius) * 0.18D));
    }

    public static double alpha(SyncedStorm storm, double distance) {
        if (storm == null || !finite(storm.intensity) || !finite(distance)) return 0.0D;
        double fade = Math.max(0.20D, 1.0D - Math.max(0.0D, distance) / MAX_VISIBLE_DISTANCE);
        return Math.min(0.20D, (0.04D + Math.max(0.0D, Math.min(1.0D, storm.intensity)) * 0.16D) * fade);
    }

    public static double cloudBaseY(double groundY) {
        if (!finite(groundY)) return MIN_CLOUD_BASE_Y;
        return Math.max(MIN_CLOUD_BASE_Y, groundY + CLOUD_BASE_OFFSET);
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
