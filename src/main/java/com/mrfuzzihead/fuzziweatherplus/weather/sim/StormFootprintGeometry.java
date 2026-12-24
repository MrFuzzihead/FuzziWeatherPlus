package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure outline sampling for the synced storm footprint. The footprint matches {@link SyncedStorm#distanceTo}
 * so client rendering, debug outlines and precipitation shafts agree on where an elongated or bowed storm is.
 */
public final class StormFootprintGeometry {

    public static final int DEFAULT_SEGMENTS = 48;

    private StormFootprintGeometry() {}

    public static List<Point> outline(SyncedStorm storm) {
        return outline(storm, DEFAULT_SEGMENTS);
    }

    public static List<Point> outline(SyncedStorm storm, int segments) {
        List<Point> points = new ArrayList<Point>();
        if (storm == null || !finite(storm.x) || !finite(storm.z) || !finite(storm.radius) || storm.radius <= 0.0D) {
            return points;
        }
        int count = segments > 0 ? Math.min(segments, 256) : DEFAULT_SEGMENTS;
        double elongation = finite(storm.elongation) ? Math.max(1.0D, Math.min(4.0D, storm.elongation)) : 1.0D;
        double orientation = finite(storm.orientation) ? storm.orientation : 0.0D;
        double bow = storm.mode == StormMode.BOW_ECHO || storm.mode == StormMode.MCS
            ? clamp01(storm.bowApex01) * storm.radius * 0.35D
            : 0.0D;

        double lineX = Math.cos(orientation);
        double lineZ = Math.sin(orientation);
        double forwardX = Math.sin(orientation);
        double forwardZ = -Math.cos(orientation);
        for (int index = 0; index < count; index++) {
            double angle = Math.PI * 2.0D * index / count;
            double along = Math.cos(angle) * storm.radius * elongation;
            double forward = Math.sin(angle) * storm.radius + bow;
            double x = storm.x + lineX * along + forwardX * forward;
            double z = storm.z + lineZ * along + forwardZ * forward;
            points.add(new Point(x, z));
        }
        return points;
    }

    private static double clamp01(float value) {
        if (!finite(value)) return 0.0D;
        if (value < 0.0F) return 0.0D;
        if (value > 1.0F) return 1.0D;
        return value;
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    public static final class Point {

        public final double x;
        public final double z;

        public Point(double x, double z) {
            this.x = x;
            this.z = z;
        }
    }
}
