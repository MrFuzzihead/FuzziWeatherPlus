package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure placeholder geometry for supercell cloud proxies.
 *
 * <p>
 * This is the supercell branch of {@link CloudProxyGeometry}. It turns the bounded mesocyclone morphology scalars
 * synced on {@link SyncedStorm} (rotation, mesocyclone radius, tilt, occlusion, hook echo, RFD notch, wall cloud,
 * inflow/outflow and overshooting top) into at most {@link CloudProxyGeometry#MAX_BOXES} axis-aligned boxes that
 * read as a rotating supercell: base slab, lower and upper tower, cap, anvil, a mesocyclone core column, a low wall
 * cloud, a hook echo on the inflow flank, a dark RFD notch on the rear flank and an optional overshooting top.
 * </p>
 *
 * <p>
 * With every morphology scalar at zero the output degrades to the legacy tilted supercell silhouette (base, lower
 * tower, upper tower, cap and, for mature storms, an anvil). All box centers stay within {@code 1.6 * radius} of the
 * storm center, no box is smaller than 2 blocks on any axis and every coordinate is finite. There is no rendering,
 * rotation model or Minecraft dependency here.
 * </p>
 */
public final class SupercellProxyGeometry {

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
    /** Rotation below this reads as a non-rotating supercell updraft and gets no mesocyclone core. */
    private static final double MESOCYCLONE_MIN_ROTATION = 0.05D;
    /** Scalar threshold at which the hook echo starts to show a flank box. */
    private static final double HOOK_MIN_SCALAR = 0.15D;
    /** Scalar threshold at which the hook echo adds its curled tip box. */
    private static final double HOOK_TIP_SCALAR = 0.45D;
    /** Scalar threshold at which the rear-flank downdraft notch appears. */
    private static final double RFD_MIN_SCALAR = 0.15D;
    /** Scalar threshold at which the wall cloud appears. */
    private static final double WALL_CLOUD_MIN_SCALAR = 0.10D;
    /** Scalar threshold at which an overshooting top punches through the anvil. */
    private static final double OVERSHOOT_MIN_SCALAR = 0.15D;
    /** Placeholder overshooting top base height in blocks. */
    private static final double OVERSHOOT_MIN_HEIGHT = 250.0D;
    /** Placeholder overshooting top growth per scalar unit, in blocks. */
    private static final double OVERSHOOT_HEIGHT_PER_SCALAR = 1800.0D;
    /** Clamp on the placeholder overshooting top height so the silhouette stays readable (and finite). */
    private static final double OVERSHOOT_MAX_HEIGHT = 1200.0D;
    /** Mesocyclone radius bounds mirrored from {@link StormRotation}. */
    private static final double MIN_MESOCYCLONE_RADIUS = StormRotation.MIN_MESOCYCLONE_RADIUS_METERS;
    private static final double MAX_MESOCYCLONE_RADIUS = StormRotation.MAX_MESOCYCLONE_RADIUS_METERS;

    private SupercellProxyGeometry() {}

    /**
     * Builds the supercell cloud proxy boxes for a synced storm.
     *
     * @param storm   synced storm state, may be {@code null}
     * @param groundY ground altitude at the storm center
     * @return a fresh mutable list of boxes, empty when the storm is missing or invalid
     */
    public static List<CloudProxyGeometry.Box> boxesFor(SyncedStorm storm, double groundY) {
        List<CloudProxyGeometry.Box> boxes = new ArrayList<CloudProxyGeometry.Box>(CloudProxyGeometry.MAX_BOXES);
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
        double superTop = top + 18.0D + 22.0D * intensity;

        double radius = clamp(storm.radius, 1.0D, MAX_RADIUS);
        double elongation = isFinite(storm.elongation) ? clamp(storm.elongation, 1.0D, 3.0D) : 1.0D;
        double orientation = isFinite(storm.orientation) ? storm.orientation : 0.0D;
        double width = clamp(radius * 1.6D, 16.0D, 640.0D);
        double depth = width / elongation;

        // Bounded tilt vector: raw tilt is synced in meters, then clamped relative to the storm so the upper
        // tower, cap, anvil and overshoot stay near the storm center.
        double maxTilt = Math.min(0.30D * radius, StormRotation.MAX_TILT_METERS);
        double tiltX = clamp(finiteOr(storm.tiltX, 0.0D), -maxTilt, maxTilt);
        double tiltZ = clamp(finiteOr(storm.tiltZ, 0.0D), -maxTilt, maxTilt);
        double tiltMagnitude = Math.hypot(tiltX, tiltZ);
        if (tiltMagnitude > maxTilt && tiltMagnitude > 0.0D) {
            double scale = maxTilt / tiltMagnitude;
            tiltX *= scale;
            tiltZ *= scale;
        }
        // Legacy supercell lean along the storm orientation, also bounded so tiny storms stay centered.
        double lean = Math.min(0.18D * width, 0.30D * radius);
        double shiftX = Math.cos(orientation) * lean + tiltX;
        double shiftZ = Math.sin(orientation) * lean + tiltZ;

        double rotation = unit(storm.updraftRotation01);
        double occlusion = unit(storm.occlusion01);
        double rfdNotch = unit(storm.rfdNotch01);
        double hookEcho = unit(storm.hookEcho01);
        double wallCloud = unit(storm.wallCloud01);
        double inflow = unit(storm.inflow01);
        double outflow = unit(storm.outflow01);
        double overshoot = unit(storm.overshootingTop01);
        double mesocycloneRadius = clamp(
            finiteOr(storm.mesocycloneRadiusMeters, MIN_MESOCYCLONE_RADIUS),
            MIN_MESOCYCLONE_RADIUS,
            MAX_MESOCYCLONE_RADIUS);

        double baseHeight = 16.0D + 12.0D * intensity;
        add(
            boxes,
            storm.x,
            base,
            storm.z,
            width * 1.1D,
            baseHeight,
            depth * 1.1D,
            alphaFor(CloudProxyGeometry.Part.BASE),
            CloudProxyGeometry.Part.BASE);

        double mid = base + (superTop - base) * 0.5D;
        double lowerBottom = base + baseHeight * 0.4D;
        add(
            boxes,
            storm.x,
            lowerBottom,
            storm.z,
            width * 0.44D,
            mid - lowerBottom,
            depth * 0.44D,
            alphaFor(CloudProxyGeometry.Part.TOWER),
            CloudProxyGeometry.Part.TOWER);

        double upperX = storm.x + shiftX;
        double upperZ = storm.z + shiftZ;
        add(
            boxes,
            upperX,
            mid,
            upperZ,
            width * 0.30D,
            superTop - mid,
            depth * 0.30D,
            alphaFor(CloudProxyGeometry.Part.TOWER),
            CloudProxyGeometry.Part.TOWER);

        double topHeight = 10.0D + 10.0D * intensity;
        add(
            boxes,
            upperX,
            superTop - topHeight,
            upperZ,
            width * 0.26D,
            topHeight,
            depth * 0.26D,
            alphaFor(CloudProxyGeometry.Part.TOP),
            CloudProxyGeometry.Part.TOP);

        double anvilTop = superTop + 4.0D;
        if (intensity >= ANVIL_INTENSITY) {
            addAnvil(boxes, upperX, upperZ, superTop, width * 2.2D, depth * 0.75D);
        }

        // Mesocyclone core column: a denser, narrower column under the tilted updraft whose width follows the
        // synced mesocyclone radius and rotation strength.
        double mesoWidth = 0.0D;
        if (rotation >= MESOCYCLONE_MIN_ROTATION) {
            double mesoScale = (0.40D + 0.35D * rotation) * (1.0D - 0.25D * occlusion);
            mesoWidth = clamp(mesocycloneRadius * 2.0D * mesoScale, MIN_SIZE, width * 0.95D);
            double mesoDepth = clamp(mesoWidth / elongation, MIN_SIZE, depth * 0.95D);
            double mesoTop = Math.max(lowerBottom + MIN_SIZE, mid + (superTop - mid) * 0.20D);
            add(
                boxes,
                storm.x,
                lowerBottom,
                storm.z,
                mesoWidth,
                mesoTop - lowerBottom,
                mesoDepth,
                alphaFor(CloudProxyGeometry.Part.MESOCYCLONE),
                CloudProxyGeometry.Part.MESOCYCLONE);
        }

        double flankSign = storm.moverHand == MoverHand.LEFT ? -1.0D : 1.0D;
        // Flank axis is perpendicular to the storm orientation; forward axis follows the orientation.
        double flankX = -Math.sin(orientation) * flankSign;
        double flankZ = Math.cos(orientation) * flankSign;
        double forwardX = Math.cos(orientation);
        double forwardZ = Math.sin(orientation);

        // Hook echo: one or two small flank boxes near the cloud base that read as a curling appendage.
        if (hookEcho >= HOOK_MIN_SCALAR) {
            double hookScale = 0.35D + 0.65D * hookEcho;
            double hookWidth = clamp(width * 0.16D * hookScale, 4.0D, width * 0.35D);
            double hookDepth = clamp(depth * 0.22D * hookScale, 4.0D, depth * 0.40D);
            double hookHeight = clamp(baseHeight * 0.80D, 6.0D, 40.0D);
            double reach = Math.min(0.85D * radius, Math.max(mesoWidth, width * 0.30D) * 0.9D);
            add(
                boxes,
                storm.x + flankX * reach,
                base,
                storm.z + flankZ * reach,
                hookWidth,
                hookHeight,
                hookDepth,
                alphaFor(CloudProxyGeometry.Part.HOOK),
                CloudProxyGeometry.Part.HOOK);
            if (hookEcho >= HOOK_TIP_SCALAR) {
                double tipX = storm.x + flankX * reach * 0.85D + forwardX * reach * 0.55D;
                double tipZ = storm.z + flankZ * reach * 0.85D + forwardZ * reach * 0.55D;
                add(
                    boxes,
                    tipX,
                    base,
                    tipZ,
                    hookWidth * 0.82D,
                    hookHeight * 0.82D,
                    hookDepth * 0.82D,
                    alphaFor(CloudProxyGeometry.Part.HOOK),
                    CloudProxyGeometry.Part.HOOK);
            }
        }

        // Rear-flank downdraft notch: a dark box behind the core on the rear flank.
        if (rfdNotch >= RFD_MIN_SCALAR) {
            double rfdScale = (0.60D + 0.40D * rfdNotch) * (0.75D + 0.25D * outflow);
            double rfdReach = Math.min(0.80D * radius, width * 0.35D * rfdScale);
            double rfdX = storm.x + flankX * rfdReach * 0.45D - forwardX * rfdReach * 0.85D;
            double rfdZ = storm.z + flankZ * rfdReach * 0.45D - forwardZ * rfdReach * 0.85D;
            add(
                boxes,
                rfdX,
                base + baseHeight * 0.15D,
                rfdZ,
                width * 0.30D * rfdScale,
                baseHeight * 0.70D,
                depth * 0.30D * rfdScale,
                alphaFor(CloudProxyGeometry.Part.RFD_NOTCH),
                CloudProxyGeometry.Part.RFD_NOTCH);
        }

        // Wall cloud: a low, narrow box hanging under the base, scaled by wall cloud strength and inflow.
        if (wallCloud >= WALL_CLOUD_MIN_SCALAR) {
            double wallStrength = clamp(0.65D * wallCloud + 0.35D * inflow, 0.0D, 1.0D);
            double wallWidth = clamp(width * (0.22D + 0.18D * wallStrength), 4.0D, width * 0.50D);
            double wallDepth = clamp(depth * (0.22D + 0.18D * wallStrength), 4.0D, depth * 0.50D);
            double wallBottom = Math.max(groundY + 8.0D, base - (14.0D + 26.0D * wallStrength));
            double wallHeight = Math.max(MIN_SIZE, base - wallBottom);
            add(
                boxes,
                storm.x + shiftX * 0.25D,
                wallBottom,
                storm.z + shiftZ * 0.25D,
                wallWidth,
                wallHeight,
                wallDepth,
                alphaFor(CloudProxyGeometry.Part.WALL_CLOUD),
                CloudProxyGeometry.Part.WALL_CLOUD);
        }

        // Overshooting top: a pale box punching above the anvil only when the updraft is vigorous enough.
        if (overshoot >= OVERSHOOT_MIN_SCALAR) {
            double overshootHeight = clamp(
                OVERSHOOT_MIN_HEIGHT + OVERSHOOT_HEIGHT_PER_SCALAR * overshoot,
                OVERSHOOT_MIN_HEIGHT,
                OVERSHOOT_MAX_HEIGHT);
            double overshootScale = 0.60D + 0.40D * overshoot;
            add(
                boxes,
                upperX,
                anvilTop,
                upperZ,
                width * 0.30D * overshootScale,
                overshootHeight,
                depth * 0.30D * overshootScale,
                alphaFor(CloudProxyGeometry.Part.OVERSHOOT),
                CloudProxyGeometry.Part.OVERSHOOT);
        }

        return boxes;
    }

    private static void addAnvil(List<CloudProxyGeometry.Box> boxes, double x, double z, double top, double sizeX,
        double sizeZ) {
        add(
            boxes,
            x,
            top - 4.0D,
            z,
            sizeX,
            8.0D,
            sizeZ,
            alphaFor(CloudProxyGeometry.Part.ANVIL),
            CloudProxyGeometry.Part.ANVIL);
    }

    private static void add(List<CloudProxyGeometry.Box> boxes, double x, double y, double z, double sizeX,
        double sizeY, double sizeZ, float alpha, CloudProxyGeometry.Part part) {
        if (boxes.size() >= CloudProxyGeometry.MAX_BOXES) return;
        double safeX = finiteOr(x, 0.0D);
        double safeY = finiteOr(y, MIN_BASE_Y);
        double safeZ = finiteOr(z, 0.0D);
        double clampedX = Math.max(MIN_SIZE, finiteOr(sizeX, MIN_SIZE));
        double clampedY = Math.max(MIN_SIZE, finiteOr(sizeY, MIN_SIZE));
        double clampedZ = Math.max(MIN_SIZE, finiteOr(sizeZ, MIN_SIZE));
        boxes.add(new CloudProxyGeometry.Box(safeX, safeY, safeZ, clampedX, clampedY, clampedZ, alpha, part));
    }

    /** Modest translucency per part; every value stays inside the renderer's readable range. */
    static float alphaFor(CloudProxyGeometry.Part part) {
        if (part == null) return 0.13F;
        switch (part) {
            case BASE:
                return 0.18F;
            case TOWER:
                return 0.15F;
            case TOP:
                return 0.20F;
            case ANVIL:
                return 0.11F;
            case MESOCYCLONE:
                return 0.22F;
            case WALL_CLOUD:
                return 0.24F;
            case HOOK:
                return 0.20F;
            case RFD_NOTCH:
                return 0.24F;
            case OVERSHOOT:
                return 0.15F;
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

    private static double finiteOr(double value, double fallback) {
        return isFinite(value) ? value : fallback;
    }

    /** Sanitizes a 0..1 morphology scalar; non-finite values read as zero. */
    private static double unit(float value) {
        if (!isFinite(value)) return 0.0D;
        return clamp(value, 0.0D, 1.0D);
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
