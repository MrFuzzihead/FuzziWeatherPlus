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
    public final MoverHand moverHand;
    public final StormRotation.Stage mesocycloneStage;
    public final float updraftRotation01;
    public final float mesocycloneRadiusMeters;
    public final float tiltX;
    public final float tiltZ;
    public final float occlusion01;
    public final float rfdNotch01;
    public final float hookEcho01;
    public final float wallCloud01;
    public final float inflow01;
    public final float outflow01;
    public final float overshootingTop01;
    public final boolean electrified;
    public final float electrificationCharge01;
    public final float chargeSeparation01;
    public final float lightningFlashRate;
    public final StormSubtype supercellSubtype;
    public final float anvil01;
    public final float coldPoolCoupling01;
    public final float precipitationEfficiency01;
    public final float hailSizeMm;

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
            0.0D,
            MoverHand.NONE,
            StormRotation.Stage.NASCENT,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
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
            0.0D,
            MoverHand.NONE,
            StormRotation.Stage.NASCENT,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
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
            0.0D,
            MoverHand.NONE,
            StormRotation.Stage.NASCENT,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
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
            0.0D,
            MoverHand.NONE,
            StormRotation.Stage.NASCENT,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation, LifecycleStage stage, double velocityXMps,
        double velocityZMps, double remainingSeconds, float hazard, boolean simulated, float organization01,
        float bowApex01, float rearInflowNotch01, double windSwathLengthMeters, double windSwathPeakMps) {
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
            organization01,
            bowApex01,
            rearInflowNotch01,
            windSwathLengthMeters,
            windSwathPeakMps,
            MoverHand.NONE,
            StormRotation.Stage.NASCENT,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation, LifecycleStage stage, double velocityXMps,
        double velocityZMps, double remainingSeconds, float hazard, boolean simulated, float organization01,
        float bowApex01, float rearInflowNotch01, double windSwathLengthMeters, double windSwathPeakMps,
        MoverHand moverHand, StormRotation.Stage mesocycloneStage, float updraftRotation01,
        float mesocycloneRadiusMeters, float tiltX, float tiltZ, float occlusion01, float rfdNotch01, float hookEcho01,
        float wallCloud01, float inflow01, float outflow01, float overshootingTop01) {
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
            organization01,
            bowApex01,
            rearInflowNotch01,
            windSwathLengthMeters,
            windSwathPeakMps,
            moverHand,
            mesocycloneStage,
            updraftRotation01,
            mesocycloneRadiusMeters,
            tiltX,
            tiltZ,
            occlusion01,
            rfdNotch01,
            hookEcho01,
            wallCloud01,
            inflow01,
            outflow01,
            overshootingTop01,
            false,
            0.0F,
            0.0F,
            0.0F);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation, LifecycleStage stage, double velocityXMps,
        double velocityZMps, double remainingSeconds, float hazard, boolean simulated, float organization01,
        float bowApex01, float rearInflowNotch01, double windSwathLengthMeters, double windSwathPeakMps,
        MoverHand moverHand, StormRotation.Stage mesocycloneStage, float updraftRotation01,
        float mesocycloneRadiusMeters, float tiltX, float tiltZ, float occlusion01, float rfdNotch01, float hookEcho01,
        float wallCloud01, float inflow01, float outflow01, float overshootingTop01, boolean electrified,
        float electrificationCharge01, float chargeSeparation01, float lightningFlashRate) {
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
            organization01,
            bowApex01,
            rearInflowNotch01,
            windSwathLengthMeters,
            windSwathPeakMps,
            moverHand,
            mesocycloneStage,
            updraftRotation01,
            mesocycloneRadiusMeters,
            tiltX,
            tiltZ,
            occlusion01,
            rfdNotch01,
            hookEcho01,
            wallCloud01,
            inflow01,
            outflow01,
            overshootingTop01,
            electrified,
            electrificationCharge01,
            chargeSeparation01,
            lightningFlashRate,
            StormSubtype.NONE,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
    }

    public SyncedStorm(long id, double x, double z, double radius, float intensity, PrecipitationType precipitationType,
        StormMode mode, float hail, float elongation, float orientation, LifecycleStage stage, double velocityXMps,
        double velocityZMps, double remainingSeconds, float hazard, boolean simulated, float organization01,
        float bowApex01, float rearInflowNotch01, double windSwathLengthMeters, double windSwathPeakMps,
        MoverHand moverHand, StormRotation.Stage mesocycloneStage, float updraftRotation01,
        float mesocycloneRadiusMeters, float tiltX, float tiltZ, float occlusion01, float rfdNotch01, float hookEcho01,
        float wallCloud01, float inflow01, float outflow01, float overshootingTop01, boolean electrified,
        float electrificationCharge01, float chargeSeparation01, float lightningFlashRate,
        StormSubtype supercellSubtype, float anvil01, float coldPoolCoupling01, float precipitationEfficiency01,
        float hailSizeMm) {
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
        this.organization01 = sanitize01(organization01);
        this.bowApex01 = sanitize01(bowApex01);
        this.rearInflowNotch01 = sanitize01(rearInflowNotch01);
        this.windSwathLengthMeters = Math.max(0.0D, windSwathLengthMeters);
        this.windSwathPeakMps = Math.max(0.0D, windSwathPeakMps);
        this.moverHand = moverHand == null ? MoverHand.NONE : moverHand;
        this.mesocycloneStage = mesocycloneStage == null ? StormRotation.Stage.NASCENT : mesocycloneStage;
        this.updraftRotation01 = sanitize01(updraftRotation01);
        this.mesocycloneRadiusMeters = Math.max(0.0F, sanitizeFinite(mesocycloneRadiusMeters));
        this.tiltX = sanitizeTilt(tiltX);
        this.tiltZ = sanitizeTilt(tiltZ);
        this.occlusion01 = sanitize01(occlusion01);
        this.rfdNotch01 = sanitize01(rfdNotch01);
        this.hookEcho01 = sanitize01(hookEcho01);
        this.wallCloud01 = sanitize01(wallCloud01);
        this.inflow01 = sanitize01(inflow01);
        this.outflow01 = sanitize01(outflow01);
        this.overshootingTop01 = sanitize01(overshootingTop01);
        this.electrified = electrified;
        this.electrificationCharge01 = sanitize01(electrificationCharge01);
        this.chargeSeparation01 = sanitize01(chargeSeparation01);
        this.lightningFlashRate = Math.max(0.0F, sanitizeFinite(lightningFlashRate));
        this.supercellSubtype = supercellSubtype == null ? StormSubtype.NONE : supercellSubtype;
        this.anvil01 = sanitize01(anvil01);
        this.coldPoolCoupling01 = sanitize01(coldPoolCoupling01);
        this.precipitationEfficiency01 = sanitize01(precipitationEfficiency01);
        this.hailSizeMm = Math.max(0.0F, Math.min(200.0F, sanitizeFinite(hailSizeMm)));
    }

    private static final float MAX_TILT_METERS = 2000.0F;

    private static float sanitizeFinite(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) ? 0.0F : value;
    }

    private static float sanitize01(float value) {
        return Math.max(0.0F, Math.min(1.0F, sanitizeFinite(value)));
    }

    private static float sanitizeTilt(float value) {
        return Math.max(-MAX_TILT_METERS, Math.min(MAX_TILT_METERS, sanitizeFinite(value)));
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
