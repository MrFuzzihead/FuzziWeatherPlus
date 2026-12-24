package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Portable state of one storm for save/reload and deterministic resume tests. */
public final class StormSnapshot {

    public final long id;
    public final StormMode mode;
    public final double x;
    public final double z;
    public final double vxBlocksPerSecond;
    public final double vzBlocksPerSecond;
    public final double windXMps;
    public final double windZMps;
    public final double ageSeconds;
    public final double lifetimeSeconds;
    public final double targetRadiusMeters;
    public final double peakIntensity;
    public final double radiusMeters;
    public final double intensity;
    public final double moisture;
    public final double phaseOffset;
    public final PrecipitationType precipitationType;
    public final LifecycleStage stage;
    public final int mergeCount;
    public final boolean active;
    public final long mergedIntoId;
    public final double lowMoistureSeconds;
    public final boolean dryDissipationStarted;
    public final double offscreenSeconds;
    public final double instability;
    public StormEvolution.Snapshot evolution;
    public CondensateBudget.Snapshot condensate;

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, LifecycleStage stage, int mergeCount, boolean active, long mergedIntoId,
        double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds) {
        this(
            id,
            mode,
            x,
            z,
            vxBlocksPerSecond,
            vzBlocksPerSecond,
            windXMps,
            windZMps,
            ageSeconds,
            lifetimeSeconds,
            targetRadiusMeters,
            peakIntensity,
            radiusMeters,
            intensity,
            moisture,
            phaseOffset,
            PrecipitationType.RAIN,
            stage,
            mergeCount,
            active,
            mergedIntoId,
            lowMoistureSeconds,
            dryDissipationStarted,
            offscreenSeconds,
            0.5D);
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds) {
        this(
            id,
            mode,
            x,
            z,
            vxBlocksPerSecond,
            vzBlocksPerSecond,
            windXMps,
            windZMps,
            ageSeconds,
            lifetimeSeconds,
            targetRadiusMeters,
            peakIntensity,
            radiusMeters,
            intensity,
            moisture,
            phaseOffset,
            precipitationType,
            stage,
            mergeCount,
            active,
            mergedIntoId,
            lowMoistureSeconds,
            dryDissipationStarted,
            offscreenSeconds,
            0.5D);
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds,
        double instability) {
        this.id = id;
        this.mode = mode;
        this.x = x;
        this.z = z;
        this.vxBlocksPerSecond = vxBlocksPerSecond;
        this.vzBlocksPerSecond = vzBlocksPerSecond;
        this.windXMps = windXMps;
        this.windZMps = windZMps;
        this.ageSeconds = ageSeconds;
        this.lifetimeSeconds = lifetimeSeconds;
        this.targetRadiusMeters = targetRadiusMeters;
        this.peakIntensity = peakIntensity;
        this.radiusMeters = radiusMeters;
        this.intensity = intensity;
        this.moisture = moisture;
        this.phaseOffset = phaseOffset;
        this.precipitationType = precipitationType;
        this.stage = stage;
        this.mergeCount = mergeCount;
        this.active = active;
        this.mergedIntoId = mergedIntoId;
        this.lowMoistureSeconds = lowMoistureSeconds;
        this.dryDissipationStarted = dryDissipationStarted;
        this.offscreenSeconds = offscreenSeconds;
        this.instability = instability;
        this.evolution = new StormEvolution(mode).snapshot();
        this.condensate = new CondensateBudget().snapshot();
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds,
        double instability, StormEvolution.Snapshot evolution, CondensateBudget.Snapshot condensate) {
        this(
            id,
            mode,
            x,
            z,
            vxBlocksPerSecond,
            vzBlocksPerSecond,
            windXMps,
            windZMps,
            ageSeconds,
            lifetimeSeconds,
            targetRadiusMeters,
            peakIntensity,
            radiusMeters,
            intensity,
            moisture,
            phaseOffset,
            precipitationType,
            stage,
            mergeCount,
            active,
            mergedIntoId,
            lowMoistureSeconds,
            dryDissipationStarted,
            offscreenSeconds,
            instability);
        if (evolution != null) this.evolution = evolution;
        if (condensate != null) this.condensate = condensate;
    }
}
