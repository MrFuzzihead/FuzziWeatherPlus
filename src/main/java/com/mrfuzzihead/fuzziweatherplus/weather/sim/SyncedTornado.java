package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Client-visible tornado state; a compact immutable transport shape synced from the simulation.
 *
 * <p>
 * All numeric fields are sanitized on construction: coordinates, velocities, age and tilt are finite (non-finite
 * values fall back to zero), strength and condensation are clamped to {@code 0..1}, physical radii/heights/winds
 * are finite and bounded ({@code radius <= 2000}, {@code height <= 500}, {@code wind <= 200}), and tilt is bounded
 * to {@code +-500}. Null enums fall back to {@link TornadoStage#NASCENT} and {@link TornadoIntensity#EFU}. This
 * keeps downstream geometry and rendering finite without every caller re-validating transport data.
 * </p>
 */
public final class SyncedTornado {

    /** Maximum synced funnel radius in meters. */
    public static final float MAX_RADIUS_METERS = 2000.0F;
    /** Maximum synced funnel height in meters. */
    public static final float MAX_HEIGHT_METERS = 500.0F;
    /** Maximum synced sustained or peak wind in m/s. */
    public static final float MAX_WIND_MPS = 200.0F;
    /** Absolute bound on synced tilt components. */
    public static final float MAX_TILT = 500.0F;

    public final long id;
    public final long parentStormId;
    public final double x;
    public final double z;
    public final double velocityXMps;
    public final double velocityZMps;
    public final double ageSeconds;
    public final TornadoStage stage;
    public final float strength01;
    public final float radiusMeters;
    public final float heightMeters;
    public final float tiltX;
    public final float tiltZ;
    public final float condensation01;
    public final float windMps;
    public final float peakWindMps;
    public final TornadoIntensity efProxy;
    public final boolean simulated;
    public final int cycleIndex;
    public final float occlusion01;
    public final float vortexCoreRadiusMeters;
    public final float debrisCloudRadiusMeters;

    /** Full canonical constructor; every field is sanitized as documented on the class. */
    public SyncedTornado(long id, long parentStormId, double x, double z, double velocityXMps, double velocityZMps,
        double ageSeconds, TornadoStage stage, float strength01, float radiusMeters, float heightMeters, float tiltX,
        float tiltZ, float condensation01, float windMps, float peakWindMps, TornadoIntensity efProxy,
        boolean simulated) {
        this(
            id,
            parentStormId,
            x,
            z,
            velocityXMps,
            velocityZMps,
            ageSeconds,
            stage,
            strength01,
            radiusMeters,
            heightMeters,
            tiltX,
            tiltZ,
            condensation01,
            windMps,
            peakWindMps,
            efProxy,
            simulated,
            1,
            0.0F,
            0.0F,
            0.0F);
    }

    /** Full M6.3c constructor including cyclic-tornadogenesis and vortex/debris funnel proxy diagnostics. */
    public SyncedTornado(long id, long parentStormId, double x, double z, double velocityXMps, double velocityZMps,
        double ageSeconds, TornadoStage stage, float strength01, float radiusMeters, float heightMeters, float tiltX,
        float tiltZ, float condensation01, float windMps, float peakWindMps, TornadoIntensity efProxy,
        boolean simulated, int cycleIndex, float occlusion01, float vortexCoreRadiusMeters,
        float debrisCloudRadiusMeters) {
        this.id = id;
        this.parentStormId = parentStormId;
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.velocityXMps = finiteOrZero(velocityXMps);
        this.velocityZMps = finiteOrZero(velocityZMps);
        this.ageSeconds = Math.max(0.0D, finiteOrZero(ageSeconds));
        this.stage = stage == null ? TornadoStage.NASCENT : stage;
        this.strength01 = clamp01(strength01);
        this.radiusMeters = clampNonNegative(radiusMeters, MAX_RADIUS_METERS);
        this.heightMeters = clampNonNegative(heightMeters, MAX_HEIGHT_METERS);
        this.tiltX = clampFinite(tiltX, -MAX_TILT, MAX_TILT);
        this.tiltZ = clampFinite(tiltZ, -MAX_TILT, MAX_TILT);
        this.condensation01 = clamp01(condensation01);
        this.windMps = clampNonNegative(windMps, MAX_WIND_MPS);
        this.peakWindMps = clampNonNegative(peakWindMps, MAX_WIND_MPS);
        this.efProxy = efProxy == null ? TornadoIntensity.EFU : efProxy;
        this.simulated = simulated;
        this.cycleIndex = Math.max(1, Math.min(64, cycleIndex));
        this.occlusion01 = clamp01(occlusion01);
        this.vortexCoreRadiusMeters = clampNonNegative(vortexCoreRadiusMeters, MAX_RADIUS_METERS);
        this.debrisCloudRadiusMeters = clampNonNegative(debrisCloudRadiusMeters, MAX_RADIUS_METERS);
    }

    /** Convenience constructor without explicit transport/tilt/wind data; fully condensed and simulated. */
    public SyncedTornado(long id, long parentStormId, double x, double z, TornadoStage stage, float strength01,
        float radiusMeters, float heightMeters) {
        this(
            id,
            parentStormId,
            x,
            z,
            0.0D,
            0.0D,
            0.0D,
            stage,
            strength01,
            radiusMeters,
            heightMeters,
            0.0F,
            0.0F,
            1.0F,
            0.0F,
            0.0F,
            TornadoIntensity.EFU,
            true);
    }

    /** Convenience constructor for transport data without an explicit simulated flag (defaults to simulated). */
    public SyncedTornado(long id, long parentStormId, double x, double z, double velocityXMps, double velocityZMps,
        double ageSeconds, TornadoStage stage, float strength01, float radiusMeters, float heightMeters, float tiltX,
        float tiltZ, float condensation01, float windMps, float peakWindMps, TornadoIntensity efProxy) {
        this(
            id,
            parentStormId,
            x,
            z,
            velocityXMps,
            velocityZMps,
            ageSeconds,
            stage,
            strength01,
            radiusMeters,
            heightMeters,
            tiltX,
            tiltZ,
            condensation01,
            windMps,
            peakWindMps,
            efProxy,
            true);
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return 0.0F;
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static float clampNonNegative(float value, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return 0.0F;
        return Math.max(0.0F, Math.min(max, value));
    }

    private static float clampFinite(float value, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return 0.0F;
        return Math.max(min, Math.min(max, value));
    }
}
