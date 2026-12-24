package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Client-visible storm state; intentionally much smaller than the server Storm. */
public final class SyncedStorm {

    public final long id;
    public final double x;
    public final double z;
    public final double radius;
    public final float intensity;
    public final PrecipitationType precipitationType;
    public final StormMode mode;
    public final float hail;
    public final float elongation;
    public final float orientation;
    public final LifecycleStage stage;
    public final double velocityXMps;
    public final double velocityZMps;
    public final double remainingSeconds;
    public final float hazard;
    public final boolean simulated;
    public final float organization01;
    public final float bowApex01;
    public final float rearInflowNotch01;
    public final double windSwathLengthMeters;
    public final double windSwathPeakMps;

    public SyncedStorm(long id, double x, double z, double radius, float intensity) {
        this(
            id,
            x,
            z,
            radius,
            intensity,
            PrecipitationType.RAIN,
            StormMode.SINGLE_CELL,
            0.0F,
            1.0F,
            0.0F,
            LifecycleStage.FORMING,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            true,
            0.0F,
            0.0F,
            0.0F,
            0.0D,
            0.0D);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity,
        PrecipitationType precipitationType) {
        this(
            id,
            x,
            z,
            radius,
            intensity,
            precipitationType,
            StormMode.SINGLE_CELL,
            0.0F,
            1.0F,
            0.0F,
            LifecycleStage.FORMING,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            true,
            0.0F,
            0.0F,
            0.0F,
            0.0D,
            0.0D);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation) {
        this(
            id,
            x,
            z,
            radius,
            intensity,
            precipitationType,
            mode,
            hail,
            elongation,
            orientation,
            LifecycleStage.FORMING,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            true,
            0.0F,
            0.0F,
            0.0F,
            0.0D,
            0.0D);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation, LifecycleStage stage, double velocityXMps,
        double velocityZMps, double remainingSeconds, float hazard, boolean simulated) {
        this(
            id,
            x,
            z,
            radius,
            intensity,
            precipitationType,
            mode,
            hail,
            elongation,
            orientation,
            stage,
            velocityXMps,
            velocityZMps,
            remainingSeconds,
            hazard,
            simulated,
            0.0F,
            0.0F,
            0.0F,
            0.0D,
            0.0D);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation, LifecycleStage stage, double velocityXMps,
        double velocityZMps, double remainingSeconds, float hazard, boolean simulated, float organization01,
        float bowApex01, float rearInflowNotch01, double windSwathLengthMeters, double windSwathPeakMps) {
        this.id = id;
        this.x = x;
        this.z = z;
        this.radius = radius;
        this.intensity = intensity;
        this.precipitationType = precipitationType == null ? PrecipitationType.RAIN : precipitationType;
        this.mode = mode == null ? StormMode.SINGLE_CELL : mode;
        this.hail = Math.max(0.0F, Math.min(1.0F, hail));
        this.elongation = Math.max(1.0F, elongation);
        this.orientation = orientation;
        this.stage = stage == null ? LifecycleStage.FORMING : stage;
        this.velocityXMps = velocityXMps;
        this.velocityZMps = velocityZMps;
        this.remainingSeconds = Math.max(0.0D, remainingSeconds);
        this.hazard = Math.max(0.0F, Math.min(1.0F, hazard));
        this.simulated = simulated;
        this.organization01 = Math.max(0.0F, Math.min(1.0F, organization01));
        this.bowApex01 = Math.max(0.0F, Math.min(1.0F, bowApex01));
        this.rearInflowNotch01 = Math.max(0.0F, Math.min(1.0F, rearInflowNotch01));
        this.windSwathLengthMeters = Math.max(0.0D, windSwathLengthMeters);
        this.windSwathPeakMps = Math.max(0.0D, windSwathPeakMps);
    }

    public double distanceTo(double sampleX, double sampleZ) {
        double dx = sampleX - x;
        double dz = sampleZ - z;
        double elong = elongation > 1.0001F ? elongation : 1.0D;
        double cos = Math.cos(orientation);
        double sin = Math.sin(orientation);
        double along = dx * cos + dz * sin;
        double forward = dx * sin - dz * cos;
        if (mode == StormMode.BOW_ECHO || mode == StormMode.MCS) {
            forward -= bowApex01 * radius * 0.35D;
        }
        return Math.sqrt((along / elong) * (along / elong) + forward * forward);
    }
}
