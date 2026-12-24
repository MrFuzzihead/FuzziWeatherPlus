package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.List;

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
        return Math.max(6.0D, Math.min(30.0D, Math.max(0.0D, storm.radius) * 0.15D));
    }

    public static double alpha(SyncedStorm storm, double distance) {
        if (storm == null || !finite(storm.intensity) || !finite(distance)) return 0.0D;
        double fade = Math.max(0.20D, 1.0D - Math.max(0.0D, distance) / MAX_VISIBLE_DISTANCE);
        return Math.min(0.14D, (0.03D + Math.max(0.0D, Math.min(1.0D, storm.intensity)) * 0.11D) * fade);
    }

    public static double cloudBaseY(double groundY) {
        if (!finite(groundY)) return MIN_CLOUD_BASE_Y;
        return Math.max(MIN_CLOUD_BASE_Y, groundY + CLOUD_BASE_OFFSET);
    }

    /**
     * Horizontal shaft footprints for a storm. Organized storms distribute precipitation along their line instead
     * of concentrating it in one central square, and bow/MCS footprints follow the same bowed arc as the cloud proxy.
     */
    public static List<Shaft> shaftsFor(SyncedStorm storm) {
        List<Shaft> shafts = new ArrayList<Shaft>();
        if (storm == null || !finite(storm.x)
            || !finite(storm.z)
            || !finite(storm.radius)
            || !finite(storm.intensity)
            || storm.radius <= 0.0D
            || storm.intensity < MIN_INTENSITY) {
            return shafts;
        }

        double orientation = finite(storm.orientation) ? storm.orientation : 0.0D;
        double elongation = finite(storm.elongation) ? Math.max(1.0D, Math.min(4.0D, storm.elongation)) : 1.0D;
        StormMode mode = storm.mode == null ? StormMode.SINGLE_CELL : storm.mode;
        double lineX = Math.cos(orientation);
        double lineZ = Math.sin(orientation);
        double forwardX = Math.sin(orientation);
        double forwardZ = -Math.cos(orientation);
        double bow = clamp01(storm.bowApex01) * storm.radius * 0.35D;

        switch (mode) {
            case MULTICELL:
                addArcShafts(shafts, storm, lineX, lineZ, forwardX, forwardZ, 3, elongation, 0.24D, 0.0D);
                break;
            case SQUALL_LINE:
                addArcShafts(shafts, storm, lineX, lineZ, forwardX, forwardZ, 4, elongation, 0.22D, 0.0D);
                break;
            case BOW_ECHO:
                addArcShafts(shafts, storm, lineX, lineZ, forwardX, forwardZ, 4, elongation, 0.20D, bow);
                break;
            case MCS:
                addArcShafts(shafts, storm, lineX, lineZ, forwardX, forwardZ, 5, elongation, 0.18D, bow);
                break;
            case SINGLE_CELL:
            case SUPERCELL:
            default:
                shafts.add(new Shaft(storm.x, storm.z, clampWidth(storm.radius * 0.18D)));
                break;
        }
        return shafts;
    }

    private static void addArcShafts(List<Shaft> shafts, SyncedStorm storm, double lineX, double lineZ, double forwardX,
        double forwardZ, int cells, double elongation, double widthFactor, double bow) {
        double lineLength = clamp(radiusForLine(storm.radius, elongation, cells), 60.0D, 820.0D);
        double spacing = lineLength / cells;
        double width = clampWidth(storm.radius * widthFactor);
        for (int index = 0; index < cells; index++) {
            double offset = (index - (cells - 1) * 0.5D) * spacing;
            double t = lineLength <= 0.0D ? 0.0D : offset / (lineLength * 0.5D);
            double arc = bow * Math.max(0.0D, 1.0D - t * t);
            double x = storm.x + lineX * offset + forwardX * arc;
            double z = storm.z + lineZ * offset + forwardZ * arc;
            shafts.add(new Shaft(x, z, width));
        }
    }

    private static double radiusForLine(double radius, double elongation, int cells) {
        if (cells == 3) return radius * Math.min(elongation, 2.0D);
        if (cells == 5) return radius * Math.min(elongation, 3.0D);
        return radius * Math.min(elongation, 2.8D);
    }

    private static double clampWidth(double width) {
        return Math.max(6.0D, Math.min(80.0D, width));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp01(float value) {
        if (!finite(value)) return 0.0D;
        if (value < 0.0F) return 0.0D;
        if (value > 1.0F) return 1.0D;
        return value;
    }

    public static final class Shaft {

        public final double x;
        public final double z;
        public final double width;

        public Shaft(double x, double z, double width) {
            this.x = x;
            this.z = z;
            this.width = width;
        }
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
