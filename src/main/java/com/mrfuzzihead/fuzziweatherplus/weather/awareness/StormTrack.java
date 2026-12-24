package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;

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
 *
 * <p>
 * Optional supercell diagnostics (mover hand, mesocyclone stage/rotation/radius, 0-1 km SRH and morphology scalars)
 * are carried for reporting only. They never change ETA, hazard or confidence math, and the forecast layer does not
 * predict splitting or occlusion.
 * </p>
 */
public final class StormTrack {

    /** Hard upper bound for a normalized radius, in blocks. */
    public static final double MAX_RADIUS_METERS = 16384.0D;

    /** Hard upper bound for a normalized remaining lifetime, in seconds (24 hours). */
    public static final double MAX_REMAINING_SECONDS = 86400.0D;

    /** Hard upper bound for one normalized velocity component, in meters per second. */
    public static final double MAX_VELOCITY_MPS = 1000.0D;

    /** Hard upper bound for a normalized helicity magnitude. */
    public static final double MAX_SRH = 10000.0D;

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
    public final MoverHand moverHand;
    public final StormRotation.Stage mesocycloneStage;
    public final float rotation01;
    public final double mesocycloneRadiusMeters;
    public final double srh0to1;
    public final float occlusion01;
    public final float hookEcho01;
    public final float rfdNotch01;
    public final float wallCloud01;
    public final float overshootingTop01;

    public StormTrack(long id, double x, double z, double velocityXMps, double velocityZMps, double radiusMeters,
        float intensity, StormMode mode, LifecycleStage stage, PrecipitationType precipitationType,
        double remainingSeconds, float hazard01, boolean simulated) {
        this(
            id,
            x,
            z,
            velocityXMps,
            velocityZMps,
            radiusMeters,
            intensity,
            mode,
            stage,
            precipitationType,
            remainingSeconds,
            hazard01,
            simulated,
            MoverHand.NONE,
            StormRotation.Stage.NASCENT,
            0.0F,
            0.0D,
            0.0D,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
    }

    /** Convenience overload carrying the core supercell rotation fields only. */
    public StormTrack(long id, double x, double z, double velocityXMps, double velocityZMps, double radiusMeters,
        float intensity, StormMode mode, LifecycleStage stage, PrecipitationType precipitationType,
        double remainingSeconds, float hazard01, boolean simulated, MoverHand moverHand, float rotation01,
        float occlusion01) {
        this(
            id,
            x,
            z,
            velocityXMps,
            velocityZMps,
            radiusMeters,
            intensity,
            mode,
            stage,
            precipitationType,
            remainingSeconds,
            hazard01,
            simulated,
            moverHand,
            StormRotation.Stage.NASCENT,
            rotation01,
            0.0D,
            0.0D,
            occlusion01,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
    }

    /** Full constructor with optional supercell diagnostics. */
    public StormTrack(long id, double x, double z, double velocityXMps, double velocityZMps, double radiusMeters,
        float intensity, StormMode mode, LifecycleStage stage, PrecipitationType precipitationType,
        double remainingSeconds, float hazard01, boolean simulated, MoverHand moverHand,
        StormRotation.Stage mesocycloneStage, float rotation01, double mesocycloneRadiusMeters, double srh0to1,
        float occlusion01, float hookEcho01, float rfdNotch01, float wallCloud01, float overshootingTop01) {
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
        this.moverHand = moverHand == null ? MoverHand.NONE : moverHand;
        this.mesocycloneStage = mesocycloneStage == null ? StormRotation.Stage.NASCENT : mesocycloneStage;
        this.rotation01 = normalizeUnit(rotation01);
        this.mesocycloneRadiusMeters = normalizeRadius(mesocycloneRadiusMeters);
        this.srh0to1 = normalizeSrh(srh0to1);
        this.occlusion01 = normalizeUnit(occlusion01);
        this.hookEcho01 = normalizeUnit(hookEcho01);
        this.rfdNotch01 = normalizeUnit(rfdNotch01);
        this.wallCloud01 = normalizeUnit(wallCloud01);
        this.overshootingTop01 = normalizeUnit(overshootingTop01);
    }

    public MoverHand moverHand() {
        return moverHand;
    }

    public StormRotation.Stage mesocycloneStage() {
        return mesocycloneStage;
    }

    public float rotation01() {
        return rotation01;
    }

    /** Alias matching the simulation field name for the rotating updraft strength. */
    public float updraftRotation01() {
        return rotation01;
    }

    public double mesocycloneRadiusMeters() {
        return mesocycloneRadiusMeters;
    }

    public double srh0to1() {
        return srh0to1;
    }

    public float occlusion01() {
        return occlusion01;
    }

    public float hookEcho01() {
        return hookEcho01;
    }

    public float rfdNotch01() {
        return rfdNotch01;
    }

    public float wallCloud01() {
        return wallCloud01;
    }

    public float overshootingTop01() {
        return overshootingTop01;
    }

    /** Short aliases used by report and command helpers. */
    public float rotation() {
        return rotation01;
    }

    public double mesocycloneRadius() {
        return mesocycloneRadiusMeters;
    }

    public float occlusion() {
        return occlusion01;
    }

    public float hookEcho() {
        return hookEcho01;
    }

    public float rfdNotch() {
        return rfdNotch01;
    }

    public float wallCloud() {
        return wallCloud01;
    }

    public float overshootingTop() {
        return overshootingTop01;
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

    private static double normalizeSrh(double value) {
        if (!isFinite(value)) return 0.0D;
        if (value > MAX_SRH) return MAX_SRH;
        if (value < -MAX_SRH) return -MAX_SRH;
        return value;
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

    private boolean hasSupercellMotion() {
        return moverHand != MoverHand.NONE || rotation01 > 0.0F
            || occlusion01 > 0.0F
            || hookEcho01 > 0.0F
            || rfdNotch01 > 0.0F
            || wallCloud01 > 0.0F
            || overshootingTop01 > 0.0F;
    }

    @Override
    public String toString() {
        String base = "StormTrack{id=" + id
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
            + simulated;
        if (hasSupercellMotion()) {
            base += ", moverHand=" + moverHand
                + ", mesocycloneStage="
                + mesocycloneStage
                + ", rotation01="
                + rotation01
                + ", mesocycloneRadius="
                + mesocycloneRadiusMeters
                + ", srh0to1="
                + srh0to1
                + ", occlusion01="
                + occlusion01
                + ", hookEcho01="
                + hookEcho01
                + ", rfdNotch01="
                + rfdNotch01
                + ", wallCloud01="
                + wallCloud01
                + ", overshootingTop01="
                + overshootingTop01;
        }
        return base + "}";
    }
}
