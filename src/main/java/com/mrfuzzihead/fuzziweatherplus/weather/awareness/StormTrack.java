package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * Immutable, Minecraft-free view of one storm at a single instant.
 *
 * <p>
 * This is the transport shape that the forecast layer consumes. It deliberately carries no world, dimension or tick
 * references so it can be unit tested and later serialized on the wire. The constructor normalizes invalid values
 * instead of throwing: non-finite coordinates become {@code 0}, non-finite or negative radii become {@code 0},
 * intensities and hazards are clamped to {@code 0..1}, remaining life is clamped to {@code 0..86400} seconds, and a
 * null mode, stage or precipitation type falls back to {@code SINGLE_CELL}, {@code FORMING} and {@code RAIN}.
 * </p>
 *
 * <p>
 * {@code simulated} is false when the owning server pauses the storm or lets it run offscreen. A non-simulated track is
 * still useful as a coarse position report, but the forecast layer must never derive an arrival time from it.
 * </p>
 */
public final class StormTrack {

    /** Hard upper bound for a normalized radius, in blocks. */
    public static final double MAX_RADIUS_METERS = 16384.0D;

    /** Hard upper bound for a normalized remaining lifetime, in seconds (24 hours). */
    public static final double MAX_REMAINING_SECONDS = 86400.0D;

    /** Hard upper bound for one normalized velocity component, in meters per second. */
    public static final double MAX_VELOCITY_MPS = 1000.0D;

    public final long id;
    public final double x;
    public final double z;
    public final double velocityXMps;
    public final double velocityZMps;
    public final double radiusMeters;
    public final float intensity;
    public final StormMode mode;
    public final LifecycleStage stage;
    public final PrecipitationType precipitationType;
    public final double remainingSeconds;
    public final float hazard01;
    public final boolean simulated;

    public StormTrack(long id, double x, double z, double velocityXMps, double velocityZMps, double radiusMeters,
        float intensity, StormMode mode, LifecycleStage stage, PrecipitationType precipitationType,
        double remainingSeconds, float hazard01, boolean simulated) {
        this.id = id;
        this.x = normalizeCoordinate(x);
        this.z = normalizeCoordinate(z);
        this.velocityXMps = normalizeVelocity(velocityXMps);
        this.velocityZMps = normalizeVelocity(velocityZMps);
        this.radiusMeters = normalizeRadius(radiusMeters);
        this.intensity = normalizeUnit(intensity);
        this.mode = mode == null ? StormMode.SINGLE_CELL : mode;
        this.stage = stage == null ? LifecycleStage.FORMING : stage;
        this.precipitationType = precipitationType == null ? PrecipitationType.RAIN : precipitationType;
        this.remainingSeconds = normalizeRemainingSeconds(remainingSeconds);
        this.hazard01 = normalizeUnit(hazard01);
        this.simulated = simulated;
    }

    private static double normalizeCoordinate(double value) {
        return isFinite(value) ? value : 0.0D;
    }

    private static double normalizeVelocity(double value) {
        if (!isFinite(value)) return 0.0D;
        if (value > MAX_VELOCITY_MPS) return MAX_VELOCITY_MPS;
        if (value < -MAX_VELOCITY_MPS) return -MAX_VELOCITY_MPS;
        return value;
    }

    private static double normalizeRadius(double value) {
        if (!isFinite(value) || value <= 0.0D) return 0.0D;
        return Math.min(value, MAX_RADIUS_METERS);
    }

    private static double normalizeRemainingSeconds(double value) {
        if (!isFinite(value) || value <= 0.0D) return 0.0D;
        return Math.min(value, MAX_REMAINING_SECONDS);
    }

    private static float normalizeUnit(float value) {
        if (!isFinite(value)) return 0.0F;
        if (value <= 0.0F) return 0.0F;
        if (value >= 1.0F) return 1.0F;
        return value;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    @Override
    public String toString() {
        return "StormTrack{id=" + id
            + ", pos=("
            + x
            + ","
            + z
            + "), velocity=("
            + velocityXMps
            + ","
            + velocityZMps
            + "), radius="
            + radiusMeters
            + ", intensity="
            + intensity
            + ", mode="
            + mode
            + ", stage="
            + stage
            + ", precipitation="
            + precipitationType
            + ", remaining="
            + remainingSeconds
            + ", hazard01="
            + hazard01
            + ", simulated="
            + simulated
            + "}";
    }
}
