package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure placeholder geometry for a synced tornado funnel.
 *
 * <p>
 * A tornado is drawn as at most {@link #MAX_BOXES} axis-aligned translucent boxes: a three-segment funnel
 * ({@link CloudProxyGeometry.Part#FUNNEL_BASE}, {@link CloudProxyGeometry.Part#FUNNEL_MID},
 * {@link CloudProxyGeometry.Part#FUNNEL_TOP}) that hangs from near the cloud base and narrows with height, plus an
 * optional low {@link CloudProxyGeometry.Part#GROUND_SWIRL} box when a well-condensed funnel reaches the ground.
 * Box centers lean with {@code tiltX}/{@code tiltZ}, with the top shifted most and the base near the surface
 * position. The result is deterministic, free of Minecraft dependencies and safe for deranged inputs: null,
 * non-finite or non-positive-radius tornadoes, invalid altitudes and funnels with condensation below
 * {@link #MIN_CONDENSATION} produce an empty list, and every emitted box has positive finite dimensions no larger
 * than {@link #MAX_EXTENT}.
 * </p>
 *
 * <p>
 * Conventions match {@link CloudProxyGeometry}: {@code x}/{@code z} are the box center on the horizontal plane,
 * {@code y} is the bottom of the box and {@code sizeY} is its full height.
 * </p>
 */
public final class TornadoProxyGeometry {

    /** Hard upper bound on the number of boxes returned for a single tornado. */
    public static final int MAX_BOXES = 4;
    /** Hard upper bound for the opt-in multi-segment/slanted/debris fidelity proxy. */
    public static final int MAX_FIDELITY_BOXES = 16;
    /** Minimum condensation for any funnel box to be visible. */
    public static final double MIN_CONDENSATION = 0.05D;
    /** Smallest dimension any box may have; keeps sizes strictly positive. */
    private static final double MIN_SIZE = 2.0D;
    /** Upper bound on any box dimension or tilt offset component. */
    private static final double MAX_EXTENT = 2000.0D;
    /** Upper bound on a tilt offset component in blocks. */
    private static final double MAX_TILT_OFFSET = 100.0D;
    /** Minimum visible funnel height in blocks. */
    private static final double MIN_FUNNEL_HEIGHT = 4.0D;
    /** Fraction of the visible funnel height below the top the base segment may dip when reaching the ground. */
    private static final double GROUND_REACH_MARGIN = 6.0D;
    /** Condensation needed before a ground-reaching funnel earns a ground swirl box. */
    private static final double GROUND_SWIRL_MIN_CONDENSATION = 0.45D;
    /** Vertical fractions for the stacked top/mid/base segments (sum to 1). */
    private static final double TOP_FRACTION = 0.30D;
    private static final double MID_FRACTION = 0.35D;
    private static final double BASE_FRACTION = 0.35D;
    /** Horizontal width factors relative to the base width. */
    private static final double MID_WIDTH_FACTOR = 0.72D;
    private static final double TOP_WIDTH_FACTOR = 0.46D;
    /** Width multiplier for the low ground swirl box. */
    private static final double GROUND_SWIRL_WIDTH_FACTOR = 1.6D;
    /** Tilt is interpreted as blocks of lean per 100 blocks of visible funnel height. */
    private static final double TILT_REFERENCE_HEIGHT = 100.0D;

    private TornadoProxyGeometry() {}

    /**
     * Builds the placeholder funnel boxes for a synced tornado.
     *
     * @param tornado    synced tornado state, may be {@code null}
     * @param groundY    ground altitude at the tornado center
     * @param cloudBaseY cloud base altitude the funnel hangs from
     * @return a fresh mutable list of at most {@link #MAX_BOXES} boxes, empty when not visible or invalid
     */
    public static List<CloudProxyGeometry.Box> boxesFor(SyncedTornado tornado, double groundY, double cloudBaseY) {
        List<CloudProxyGeometry.Box> boxes = new ArrayList<CloudProxyGeometry.Box>(MAX_BOXES);
        if (tornado == null || !isFinite(groundY)
            || !isFinite(cloudBaseY)
            || !isFinite(tornado.x)
            || !isFinite(tornado.z)
            || !isFinite(tornado.strength01)
            || !isFinite(tornado.radiusMeters)
            || !isFinite(tornado.heightMeters)
            || !isFinite(tornado.tiltX)
            || !isFinite(tornado.tiltZ)
            || !isFinite(tornado.condensation01)
            || tornado.radiusMeters <= 0.0F
            || cloudBaseY <= groundY
            || tornado.condensation01 < MIN_CONDENSATION) {
            return boxes;
        }

        double condensation = clamp(tornado.condensation01, 0.0D, 1.0D);
        double strength = clamp(tornado.strength01, 0.0D, 1.0D);
        double radius = clamp(tornado.radiusMeters, 0.0D, SyncedTornado.MAX_RADIUS_METERS);

        double maxFunnelHeight = Math.max(MIN_FUNNEL_HEIGHT, cloudBaseY - groundY - 2.0D);
        double funnelHeight = clamp(tornado.heightMeters, MIN_FUNNEL_HEIGHT, maxFunnelHeight);
        // Condensation shortens the visible funnel from the ground upward while keeping a minimum stub.
        double visibleHeight = clamp(funnelHeight * condensation, MIN_FUNNEL_HEIGHT, funnelHeight);

        double top = Math.max(groundY + MIN_FUNNEL_HEIGHT, cloudBaseY - MIN_FUNNEL_HEIGHT);
        double bottom = Math.max(groundY + 1.0D, top - visibleHeight);
        double span = top - bottom;
        if (!(span >= MIN_SIZE)) return boxes;

        TornadoStage stage = tornado.stage == null ? TornadoStage.NASCENT : tornado.stage;
        double stageWidth = stageWidthScale(stage);
        double strengthWidth = 0.55D + 0.45D * strength;
        double condensationWidth = 0.80D + 0.20D * condensation;
        double baseWidth = clamp(radius * 2.0D * strengthWidth * stageWidth * condensationWidth, MIN_SIZE, MAX_EXTENT);
        double midWidth = clamp(baseWidth * MID_WIDTH_FACTOR, MIN_SIZE, MAX_EXTENT);
        double topWidth = clamp(baseWidth * TOP_WIDTH_FACTOR, MIN_SIZE, MAX_EXTENT);

        double baseHeight = Math.max(MIN_SIZE, span * BASE_FRACTION);
        double midHeight = Math.max(MIN_SIZE, span * MID_FRACTION);
        double topHeight = Math.max(MIN_SIZE, span * TOP_FRACTION);

        double baseY = bottom;
        double midY = clamp(bottom + baseHeight, bottom, top - MIN_SIZE);
        double topY = top - topHeight;

        double baseCenterFraction = (baseY + baseHeight * 0.5D - bottom) / span;
        double midCenterFraction = (midY + midHeight * 0.5D - bottom) / span;
        double topCenterFraction = (topY + topHeight * 0.5D - bottom) / span;
        double tiltSpan = span / TILT_REFERENCE_HEIGHT;

        double baseX = tornado.x + tiltOffset(tornado.tiltX, tiltSpan, baseCenterFraction);
        double baseZ = tornado.z + tiltOffset(tornado.tiltZ, tiltSpan, baseCenterFraction);
        double midX = tornado.x + tiltOffset(tornado.tiltX, tiltSpan, midCenterFraction);
        double midZ = tornado.z + tiltOffset(tornado.tiltZ, tiltSpan, midCenterFraction);
        double topX = tornado.x + tiltOffset(tornado.tiltX, tiltSpan, topCenterFraction);
        double topZ = tornado.z + tiltOffset(tornado.tiltZ, tiltSpan, topCenterFraction);

        add(boxes, baseX, baseY, baseZ, baseWidth, baseHeight, baseWidth, CloudProxyGeometry.Part.FUNNEL_BASE);
        add(boxes, midX, midY, midZ, midWidth, midHeight, midWidth, CloudProxyGeometry.Part.FUNNEL_MID);
        add(boxes, topX, topY, topZ, topWidth, topHeight, topWidth, CloudProxyGeometry.Part.FUNNEL_TOP);

        if (condensation >= GROUND_SWIRL_MIN_CONDENSATION && bottom <= groundY + GROUND_REACH_MARGIN) {
            double swirlWidth = clamp(baseWidth * GROUND_SWIRL_WIDTH_FACTOR, MIN_SIZE, MAX_EXTENT);
            double swirlY = Math.max(groundY + 1.0D, bottom);
            double swirlHeight = clamp(span * 0.10D, MIN_SIZE, 8.0D);
            swirlHeight = Math.min(swirlHeight, Math.max(MIN_SIZE, top - swirlY));
            add(boxes, baseX, swirlY, baseZ, swirlWidth, swirlHeight, swirlWidth, CloudProxyGeometry.Part.GROUND_SWIRL);
        }
        return boxes;
    }

    /**
     * Opt-in bounded multi-segment/slanted funnel and debris-cloud proxy for M6.3c. Returns at most
     * {@link #MAX_FIDELITY_BOXES} boxes; deterministic, finite and bounded; no CFD or damage modeling.
     */
    public static List<CloudProxyGeometry.Box> boxesForFidelity(SyncedTornado tornado, double groundY,
        double cloudBaseY, int segments, double tiltGain, double debrisGain) {
        List<CloudProxyGeometry.Box> boxes = new ArrayList<CloudProxyGeometry.Box>();
        if (tornado == null || !isFinite(groundY)
            || !isFinite(cloudBaseY)
            || !isFinite(tornado.x)
            || !isFinite(tornado.z)
            || !isFinite(tornado.strength01)
            || !isFinite(tornado.radiusMeters)
            || !isFinite(tornado.heightMeters)
            || !isFinite(tornado.tiltX)
            || !isFinite(tornado.tiltZ)
            || !isFinite(tornado.condensation01)
            || tornado.radiusMeters <= 0.0F
            || cloudBaseY <= groundY
            || tornado.condensation01 < MIN_CONDENSATION) {
            return boxes;
        }
        int count = Math.max(3, Math.min(9, segments));
        double condensation = clamp(tornado.condensation01, 0.0D, 1.0D);
        double strength = clamp(tornado.strength01, 0.0D, 1.0D);
        double radius = clamp(tornado.radiusMeters, 0.0D, SyncedTornado.MAX_RADIUS_METERS);
        double maxFunnelHeight = Math.max(MIN_FUNNEL_HEIGHT, cloudBaseY - groundY - 2.0D);
        double funnelHeight = clamp(tornado.heightMeters, MIN_FUNNEL_HEIGHT, maxFunnelHeight);
        double visibleHeight = clamp(funnelHeight * condensation, MIN_FUNNEL_HEIGHT, funnelHeight);
        double top = Math.max(groundY + MIN_FUNNEL_HEIGHT, cloudBaseY - MIN_FUNNEL_HEIGHT);
        double bottom = Math.max(groundY + 1.0D, top - visibleHeight);
        double span = top - bottom;
        if (!(span >= MIN_SIZE)) return boxes;
        TornadoStage stage = tornado.stage == null ? TornadoStage.NASCENT : tornado.stage;
        double occlusion = clamp(isFinite(tornado.occlusion01) ? tornado.occlusion01 : 0.0D, 0.0D, 1.0D);
        double syncedVortexRadius = isFinite(tornado.vortexCoreRadiusMeters)
            ? clamp(tornado.vortexCoreRadiusMeters, 0.0D, SyncedTornado.MAX_RADIUS_METERS)
            : 0.0D;
        double baseWidth = syncedVortexRadius > 0.0D
            ? clamp(
                syncedVortexRadius * 2.0D * (0.85D + 0.15D * condensation) * (1.0D - 0.25D * occlusion),
                MIN_SIZE,
                MAX_EXTENT)
            : clamp(
                radius * 2.0D
                    * (0.55D + 0.45D * strength)
                    * stageWidthScale(stage)
                    * (0.80D + 0.20D * condensation)
                    * (1.0D - 0.25D * occlusion),
                MIN_SIZE,
                MAX_EXTENT);
        double safeTiltGain = clamp(isFinite(tiltGain) ? tiltGain : 1.0D, 0.0D, 2.0D) * (1.0D + 0.35D * occlusion);
        double tiltSpan = span / TILT_REFERENCE_HEIGHT;
        double segmentHeight = Math.max(MIN_SIZE, span / count);
        for (int index = 0; index < count; index++) {
            double t = (index + 0.5D) / count;
            double width = clamp(baseWidth * (1.0D - 0.58D * t), MIN_SIZE, MAX_EXTENT);
            double cx = tornado.x
                + clamp(tornado.tiltX * safeTiltGain * tiltSpan * t, -MAX_TILT_OFFSET, MAX_TILT_OFFSET);
            double cz = tornado.z
                + clamp(tornado.tiltZ * safeTiltGain * tiltSpan * t, -MAX_TILT_OFFSET, MAX_TILT_OFFSET);
            double cy = clamp(
                bottom + (top - bottom) * t - segmentHeight * 0.5D,
                bottom,
                Math.max(bottom, top - MIN_SIZE));
            CloudProxyGeometry.Part part = t < 0.34D ? CloudProxyGeometry.Part.FUNNEL_BASE
                : (t < 0.67D ? CloudProxyGeometry.Part.FUNNEL_MID : CloudProxyGeometry.Part.FUNNEL_TOP);
            addWithLimit(boxes, MAX_FIDELITY_BOXES, cx, cy, cz, width, segmentHeight, width, part);
        }
        double safeDebrisGain = clamp(isFinite(debrisGain) ? debrisGain : 0.0D, 0.0D, 2.0D);
        if (safeDebrisGain > 0.0D && condensation >= GROUND_SWIRL_MIN_CONDENSATION) {
            double syncedDebrisRadius = isFinite(tornado.debrisCloudRadiusMeters)
                ? clamp(tornado.debrisCloudRadiusMeters, 0.0D, SyncedTornado.MAX_RADIUS_METERS)
                : 0.0D;
            double debrisWidth = clamp(
                syncedDebrisRadius > 0.0D ? syncedDebrisRadius * 2.0D
                    : baseWidth * (1.35D + 0.85D * strength) * (0.5D + 0.5D * safeDebrisGain),
                MIN_SIZE,
                MAX_EXTENT);
            double debrisHeight = clamp(span * 0.10D, MIN_SIZE, 10.0D);
            addWithLimit(
                boxes,
                MAX_FIDELITY_BOXES,
                tornado.x,
                Math.max(groundY + 1.0D, bottom),
                tornado.z,
                debrisWidth,
                debrisHeight,
                debrisWidth,
                CloudProxyGeometry.Part.DEBRIS_CLOUD);
        }
        return boxes;
    }

    private static void addWithLimit(List<CloudProxyGeometry.Box> boxes, int limit, double x, double y, double z,
        double sizeX, double sizeY, double sizeZ, CloudProxyGeometry.Part part) {
        if (boxes.size() >= limit) return;
        double safeX = isFinite(x) ? x : 0.0D;
        double safeY = isFinite(y) ? y : 0.0D;
        double safeZ = isFinite(z) ? z : 0.0D;
        double safeSizeX = clamp(isFinite(sizeX) ? sizeX : MIN_SIZE, MIN_SIZE, MAX_EXTENT);
        double safeSizeY = clamp(isFinite(sizeY) ? sizeY : MIN_SIZE, MIN_SIZE, MAX_EXTENT);
        double safeSizeZ = clamp(isFinite(sizeZ) ? sizeZ : MIN_SIZE, MIN_SIZE, MAX_EXTENT);
        boxes.add(
            new CloudProxyGeometry.Box(safeX, safeY, safeZ, safeSizeX, safeSizeY, safeSizeZ, alphaFor(part), part));
    }

    private static double stageWidthScale(TornadoStage stage) {
        switch (stage) {
            case NASCENT:
                return 0.70D;
            case ORGANIZING:
                return 0.88D;
            case MATURE:
                return 1.00D;
            case DECAYING:
                return 0.82D;
            case ROPE_OUT:
                return 0.55D;
            default:
                return 1.00D;
        }
    }

    private static double tiltOffset(float tilt, double tiltSpan, double verticalFraction) {
        double offset = tilt * tiltSpan * clamp(verticalFraction, 0.0D, 1.0D);
        return clamp(offset, -MAX_TILT_OFFSET, MAX_TILT_OFFSET);
    }

    private static void add(List<CloudProxyGeometry.Box> boxes, double x, double y, double z, double sizeX,
        double sizeY, double sizeZ, CloudProxyGeometry.Part part) {
        if (boxes.size() >= MAX_BOXES) return;
        double safeX = isFinite(x) ? x : 0.0D;
        double safeY = isFinite(y) ? y : 0.0D;
        double safeZ = isFinite(z) ? z : 0.0D;
        double safeSizeX = clamp(isFinite(sizeX) ? sizeX : MIN_SIZE, MIN_SIZE, MAX_EXTENT);
        double safeSizeY = clamp(isFinite(sizeY) ? sizeY : MIN_SIZE, MIN_SIZE, MAX_EXTENT);
        double safeSizeZ = clamp(isFinite(sizeZ) ? sizeZ : MIN_SIZE, MIN_SIZE, MAX_EXTENT);
        boxes.add(
            new CloudProxyGeometry.Box(safeX, safeY, safeZ, safeSizeX, safeSizeY, safeSizeZ, alphaFor(part), part));
    }

    /** Modest translucency per funnel part, matching the values exposed by {@link CloudProxyGeometry}. */
    static float alphaFor(CloudProxyGeometry.Part part) {
        if (part == null) return 0.13F;
        switch (part) {
            case FUNNEL_TOP:
                return 0.12F;
            case FUNNEL_MID:
                return 0.16F;
            case FUNNEL_BASE:
                return 0.22F;
            case GROUND_SWIRL:
                return 0.28F;
            case DEBRIS_CLOUD:
                return 0.30F;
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
}
