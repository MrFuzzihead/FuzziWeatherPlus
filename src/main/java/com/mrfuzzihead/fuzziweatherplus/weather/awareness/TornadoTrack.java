package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

/**
 * Immutable, Minecraft-free view of one tornado at a single instant.
 *
 * <p>
 * The track is a reporting and diagnostic shape only. It deliberately carries no future path, ETA, genesis
 * forecast, damage or gameplay fields: tornadogenesis is a bounded deterministic surrogate, the EF class is a
 * wind-speed proxy rather than a damage survey, and no block or entity damage is modeled.
 * </p>
 *
 * <p>
 * Numeric fields are sanitized on construction: non-finite coordinates, velocities and age become {@code 0},
 * strength and condensation are clamped to {@code 0..1}, and radius/height/wind are finite and bounded. A null
 * stage or EF proxy falls back to {@link TornadoStage#NASCENT} or {@link TornadoIntensity#EFU}.
 * </p>
 */
public final class TornadoTrack {

    /** Maximum normalized radius in meters, matching the client transport bound. */
    public static final float MAX_RADIUS_METERS = 2000.0F;
    /** Maximum normalized height in meters, matching the client transport bound. */
    public static final float MAX_HEIGHT_METERS = 500.0F;
    /** Maximum normalized wind speed in meters per second, matching the client transport bound. */
    public static final float MAX_WIND_MPS = 200.0F;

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
    public final float condensation01;
    public final float windMps;
    public final float peakWindMps;
    public final TornadoIntensity efProxy;
    public final boolean simulated;

    public TornadoTrack(long id, long parentStormId, double x, double z, double velocityXMps, double velocityZMps,
        double ageSeconds, TornadoStage stage, float strength01, float radiusMeters, float heightMeters,
        float condensation01, float windMps, float peakWindMps, TornadoIntensity efProxy, boolean simulated) {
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
        this.condensation01 = clamp01(condensation01);
        this.windMps = clampNonNegative(windMps, MAX_WIND_MPS);
        this.peakWindMps = clampNonNegative(peakWindMps, MAX_WIND_MPS);
        this.efProxy = efProxy == null ? TornadoIntensity.EFU : efProxy;
        this.simulated = simulated;
    }

    public long id() {
        return id;
    }

    public long parentStormId() {
        return parentStormId;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double velocityXMps() {
        return velocityXMps;
    }

    public double velocityZMps() {
        return velocityZMps;
    }

    public double ageSeconds() {
        return ageSeconds;
    }

    public TornadoStage stage() {
        return stage;
    }

    public float strength01() {
        return strength01;
    }

    /** Alias for the normalized vortex strength. */
    public float strength() {
        return strength01;
    }

    public float radiusMeters() {
        return radiusMeters;
    }

    public float heightMeters() {
        return heightMeters;
    }

    public float condensation01() {
        return condensation01;
    }

    public float windMps() {
        return windMps;
    }

    public float peakWindMps() {
        return peakWindMps;
    }

    /** Wind-speed-derived EF presentation proxy, not a damage survey. */
    public TornadoIntensity efProxy() {
        return efProxy;
    }

    /** Alias matching {@code Tornado.intensity()}. */
    public TornadoIntensity intensity() {
        return efProxy;
    }

    /** False while paused offscreen, paused with its parent, or finished. */
    public boolean simulated() {
        return simulated;
    }

    /** True when the track cannot support honest diagnostics beyond its last known state. */
    public boolean paused() {
        return !simulated;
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
}
