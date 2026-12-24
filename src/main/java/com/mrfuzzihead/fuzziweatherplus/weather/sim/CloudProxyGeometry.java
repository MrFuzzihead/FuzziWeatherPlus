package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure geometry for crude, placeholder cloud volumes derived from a synced storm.
 *
 * <p>
 * The result is intentionally low fidelity: a handful of axis-aligned translucent boxes that make the storm
 * silhouette readable (base slab, tower, cap and optional anvil) without any rendering, rotation model or
 * Minecraft dependency. The renderer is expected to turn these boxes into translucent quads.
 * </p>
 *
 * <p>
 * Conventions: {@link Box#x} and {@link Box#z} are the box center on the horizontal plane, while {@link Box#y}
 * is the BOTTOM of the box and {@link Box#sizeY} is its full height, so a box spans {@code y} to
 * {@code y + sizeY}.
 * </p>
 */
public final class CloudProxyGeometry {

    /** Hard upper bound on the number of boxes returned for a single storm. */
    public static final int MAX_BOXES = 8;

    /** Vertical offset from the ground to the nominal cloud base. */
    private static final double BASE_OFFSET = 72.0D;
    /** Cloud base is never allowed below this altitude, so proxies stay in the sky. */
    private static final double MIN_BASE_Y = 80.0D;
    /** Smallest dimension any box may have; keeps sizes strictly positive. */
    private static final double MIN_SIZE = 2.0D;
    /** Storm radius is clamped for geometry so deranged inputs cannot produce absurd boxes. */
    private static final double MAX_RADIUS = 400.0D;
    /** Intensity at which a mature storm grows an anvil. */
    private static final float ANVIL_INTENSITY = 0.65F;

    private CloudProxyGeometry() {}

    /** A coarse category for a cloud box, useful for renderer tinting and debugging. */
    public enum Part {
        BASE,
        TOWER,
        TOP,
        ANVIL,
        LINE
    }

    /**
     * Builds the cloud proxy boxes for a synced storm.
     *
     * @param storm   synced storm state, may be {@code null}
     * @param groundY ground altitude at the storm center
     * @return a fresh mutable list of boxes, empty when the storm is missing or invalid
     */
    public static List<Box> boxesFor(SyncedStorm storm, double groundY) {
        List<Box> boxes = new ArrayList<Box>(MAX_BOXES);
        if (storm == null || !isFinite(groundY)
            || !isFinite(storm.x)
            || !isFinite(storm.z)
            || !isFinite(storm.radius)
            || storm.radius <= 0.0D
            || !isFinite(storm.intensity)) {
            return boxes;
        }

        double intensity = clamp(storm.intensity, 0.0D, 1.0D);
        double base = Math.max(MIN_BASE_Y, groundY + BASE_OFFSET);
        double top = base + 40.0D + 90.0D * intensity;

        double radius = clamp(storm.radius, 1.0D, MAX_RADIUS);
        double elongation = isFinite(storm.elongation) ? clamp(storm.elongation, 1.0D, 3.0D) : 1.0D;
        double orientation = isFinite(storm.orientation) ? storm.orientation : 0.0D;
        double width = clamp(radius * 1.6D, 16.0D, 640.0D);
        double depth = width / elongation;

        StormMode mode = storm.mode == null ? StormMode.SINGLE_CELL : storm.mode;
        switch (mode) {
            case MULTICELL:
                addMulticell(boxes, storm, base, top, width, depth, intensity, orientation);
                break;
            case SQUALL_LINE:
                addSquallLine(boxes, storm, base, top, radius, intensity, elongation, orientation);
                break;
            case BOW_ECHO:
                addBowEcho(boxes, storm, base, top, width, depth, radius, intensity, elongation, orientation);
                break;
            case MCS:
                addMcs(boxes, storm, base, top, width, depth, radius, intensity, elongation, orientation);
                break;
            case SUPERCELL:
                addSupercell(boxes, storm, base, top, width, depth, intensity, orientation);
                break;
            default:
                addSingleCell(boxes, storm, base, top, width, depth, intensity);
                break;
        }
        return boxes;
    }

    private static void addSingleCell(List<Box> boxes, SyncedStorm storm, double base, double top, double width,
        double depth, double intensity) {
        double baseHeight = 18.0D + 14.0D * intensity;
        add(boxes, storm.x, base, storm.z, width, baseHeight, depth, Part.BASE);

        double towerBottom = base + baseHeight * 0.5D;
        double towerTop = Math.max(towerBottom + 6.0D, top - 10.0D);
        add(boxes, storm.x, towerBottom, storm.z, width * 0.42D, towerTop - towerBottom, depth * 0.42D, Part.TOWER);

        double topHeight = 10.0D + 10.0D * intensity;
        add(boxes, storm.x, top - topHeight, storm.z, width * 0.32D, topHeight, depth * 0.32D, Part.TOP);

        if (intensity >= ANVIL_INTENSITY) {
            addAnvil(boxes, storm.x, storm.z, top, width * 2.0D, depth * 0.7D);
        }
    }

    private static void addSupercell(List<Box> boxes, SyncedStorm storm, double base, double top, double width,
        double depth, double intensity, double orientation) {
        double superTop = top + 18.0D + 22.0D * intensity;
        double baseHeight = 16.0D + 12.0D * intensity;
        add(boxes, storm.x, base, storm.z, width * 1.1D, baseHeight, depth * 1.1D, Part.BASE);

        double mid = base + (superTop - base) * 0.5D;
        double lowerBottom = base + baseHeight * 0.4D;
        add(boxes, storm.x, lowerBottom, storm.z, width * 0.44D, mid - lowerBottom, depth * 0.44D, Part.TOWER);

        // The upper tower leans along the storm orientation so the profile reads as a tilted updraft.
        double tilt = 0.18D * width;
        double upperX = storm.x + Math.cos(orientation) * tilt;
        double upperZ = storm.z + Math.sin(orientation) * tilt;
        add(boxes, upperX, mid, upperZ, width * 0.30D, superTop - mid, depth * 0.30D, Part.TOWER);

        double topHeight = 10.0D + 10.0D * intensity;
        add(boxes, upperX, superTop - topHeight, upperZ, width * 0.26D, topHeight, depth * 0.26D, Part.TOP);

        if (intensity >= ANVIL_INTENSITY) {
            addAnvil(boxes, storm.x, storm.z, superTop, width * 2.2D, depth * 0.75D);
        }
    }

    private static void addMulticell(List<Box> boxes, SyncedStorm storm, double base, double top, double width,
        double depth, double intensity, double orientation) {
        double spacing = width * 0.62D;
        double perpX = -Math.sin(orientation);
        double perpZ = Math.cos(orientation);
        double cellHeight = (18.0D + 14.0D * intensity) * 0.9D;

        for (int index = -1; index <= 1; index++) {
            double cellX = storm.x + perpX * spacing * index;
            double cellZ = storm.z + perpZ * spacing * index;
            add(boxes, cellX, base, cellZ, width * 0.62D, cellHeight, depth * 0.62D, Part.BASE);
        }

        double towerBottom = base + cellHeight * 0.5D;
        double towerTop = Math.max(towerBottom + 6.0D, top - 10.0D);
        add(boxes, storm.x, towerBottom, storm.z, width * 0.34D, towerTop - towerBottom, depth * 0.34D, Part.TOWER);

        double topHeight = 10.0D + 10.0D * intensity;
        add(boxes, storm.x, top - topHeight, storm.z, width * 0.26D, topHeight, depth * 0.26D, Part.TOP);
    }

    private static void addSquallLine(List<Box> boxes, SyncedStorm storm, double base, double top, double radius,
        double intensity, double elongation, double orientation) {
        double lineLength = lineLengthFor(radius, elongation, 4);
        addArcLine(boxes, storm, base, radius, intensity, elongation, orientation, 4, 0.0D, 0.9D, 0.30D);

        if (intensity >= ANVIL_INTENSITY) {
            addLineAnvil(
                boxes,
                storm,
                storm.x,
                storm.z,
                top,
                lineLength,
                lineSegmentLength(lineLength, 4),
                orientation);
        }
    }

    private static void addBowEcho(List<Box> boxes, SyncedStorm storm, double base, double top, double width,
        double depth, double radius, double intensity, double elongation, double orientation) {
        double lineLength = lineLengthFor(radius, elongation, 4);
        double bowScale = 0.38D;
        double cellHeight = addArcLine(
            boxes,
            storm,
            base,
            radius,
            intensity,
            elongation,
            orientation,
            4,
            bowScale,
            1.0D,
            0.34D);
        double bow = clamp(bowApex(storm), 0.0D, 1.0D) * radius * bowScale;
        double apexX = storm.x + Math.sin(orientation) * bow;
        double apexZ = storm.z - Math.cos(orientation) * bow;
        addTower(boxes, apexX, apexZ, base, top, width, depth, cellHeight, 0.34D);

        if (intensity >= ANVIL_INTENSITY) {
            addLineAnvil(boxes, storm, apexX, apexZ, top, lineLength, lineSegmentLength(lineLength, 4), orientation);
        }
    }

    private static void addMcs(List<Box> boxes, SyncedStorm storm, double base, double top, double width, double depth,
        double radius, double intensity, double elongation, double orientation) {
        double lineLength = lineLengthFor(radius, elongation, 5);
        double bowScale = 0.30D;
        double cellHeight = addArcLine(
            boxes,
            storm,
            base,
            radius,
            intensity,
            elongation,
            orientation,
            5,
            bowScale,
            1.05D,
            0.42D);
        double bow = clamp(bowApex(storm), 0.0D, 1.0D) * radius * bowScale;
        double apexX = storm.x + Math.sin(orientation) * bow;
        double apexZ = storm.z - Math.cos(orientation) * bow;
        addTower(boxes, apexX, apexZ, base, top, width, depth, cellHeight, 0.40D);
        double topHeight = 10.0D + 10.0D * intensity;
        add(boxes, apexX, top - topHeight, apexZ, width * 0.28D, topHeight, depth * 0.28D, Part.TOP);

        if (intensity >= ANVIL_INTENSITY) {
            addLineAnvil(boxes, storm, apexX, apexZ, top, lineLength, lineSegmentLength(lineLength, 5), orientation);
        }
    }

    private static double addArcLine(List<Box> boxes, SyncedStorm storm, double base, double radius, double intensity,
        double elongation, double orientation, int cells, double bowScale, double heightScale, double depthScale) {
        double lineLength = lineLengthFor(radius, elongation, cells);
        double spacing = lineLength / cells;
        double segmentLength = Math.max(18.0D, spacing * 1.15D);
        double segmentDepth = Math.max(18.0D, Math.min(180.0D, radius * depthScale));
        double cellHeight = (12.0D + 10.0D * intensity) * heightScale;
        double lineX = Math.cos(orientation);
        double lineZ = Math.sin(orientation);
        double forwardX = Math.sin(orientation);
        double forwardZ = -Math.cos(orientation);
        double bow = clamp(bowApex(storm), 0.0D, 1.0D) * radius * bowScale;

        for (int index = 0; index < cells; index++) {
            double offset = (index - (cells - 1) * 0.5D) * spacing;
            double t = lineLength <= 0.0D ? 0.0D : offset / (lineLength * 0.5D);
            double arc = bow * Math.max(0.0D, 1.0D - t * t);
            double cx = storm.x + lineX * offset + forwardX * arc;
            double cz = storm.z + lineZ * offset + forwardZ * arc;
            double sizeX = Math.abs(lineX) * segmentLength + Math.abs(forwardX) * segmentDepth;
            double sizeZ = Math.abs(lineZ) * segmentLength + Math.abs(forwardZ) * segmentDepth;
            add(boxes, cx, base, cz, sizeX, cellHeight, sizeZ, Part.LINE);
        }
        return cellHeight;
    }

    private static void addTower(List<Box> boxes, double x, double z, double base, double top, double width,
        double depth, double cellHeight, double towerScale) {
        double towerBottom = base + cellHeight * 0.5D;
        double towerTop = Math.max(towerBottom + 6.0D, top - 10.0D);
        add(boxes, x, towerBottom, z, width * towerScale, towerTop - towerBottom, depth * towerScale, Part.TOWER);
    }

    private static void addLineAnvil(List<Box> boxes, SyncedStorm storm, double x, double z, double top,
        double lineLength, double segmentWidth, double orientation) {
        double dirX = Math.cos(orientation);
        double dirZ = Math.sin(orientation);
        double spanX = Math.abs(dirX) * lineLength + segmentWidth;
        double spanZ = Math.abs(dirZ) * lineLength + segmentWidth;
        addAnvil(boxes, x, z, top, spanX * 1.1D, spanZ * 1.1D);
    }

    private static double lineLengthFor(double radius, double elongation, int cells) {
        if (cells == 5) return clamp(radius * Math.min(elongation, 3.0D), 150.0D, 820.0D);
        return clamp(radius * Math.min(elongation, 2.8D), 96.0D, 720.0D);
    }

    private static double lineSegmentLength(double lineLength, int cells) {
        return Math.max(18.0D, lineLength / cells * 1.15D);
    }

    private static double bowApex(SyncedStorm storm) {
        return isFinite(storm.bowApex01) ? storm.bowApex01 : 0.0D;
    }

    private static void addAnvil(List<Box> boxes, double x, double z, double top, double sizeX, double sizeZ) {
        add(boxes, x, top - 4.0D, z, sizeX, 8.0D, sizeZ, Part.ANVIL);
    }

    private static void add(List<Box> boxes, double x, double y, double z, double sizeX, double sizeY, double sizeZ,
        Part part) {
        if (boxes.size() >= MAX_BOXES) return;
        double clampedX = Math.max(MIN_SIZE, sizeX);
        double clampedY = Math.max(MIN_SIZE, sizeY);
        double clampedZ = Math.max(MIN_SIZE, sizeZ);
        boxes.add(new Box(x, y, z, clampedX, clampedY, clampedZ, alphaFor(part), part));
    }

    /** Modest translucency per part; the renderer may scale these further. */
    private static float alphaFor(Part part) {
        switch (part) {
            case BASE:
                return 0.18F;
            case TOWER:
                return 0.15F;
            case TOP:
                return 0.20F;
            case ANVIL:
                return 0.11F;
            default:
                return 0.13F;
        }
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    /**
     * One axis-aligned translucent cloud box.
     *
     * <p>
     * {@code x} and {@code z} are the box center, {@code y} is the BOTTOM of the box and {@code sizeY} is its
     * height, so the box spans {@code y} to {@code y + sizeY}. {@code alpha} is the intended translucency.
     * </p>
     */
    public static final class Box {

        public final double x, y, z;
        public final double sizeX, sizeY, sizeZ;
        public final float alpha;
        public final Part part;

        public Box(double x, double y, double z, double sizeX, double sizeY, double sizeZ, float alpha, Part part) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            this.alpha = alpha;
            this.part = part == null ? Part.BASE : part;
        }

        @Override
        public String toString() {
            String template = "Box[%s @ %s,%s,%s size %sx%sx%s alpha %s]";
            return String.format(template, part, x, y, z, sizeX, sizeY, sizeZ, alpha);
        }
    }
}
