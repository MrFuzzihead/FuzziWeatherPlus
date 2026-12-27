package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import com.mrfuzzihead.fuzziweatherplus.weather.lightning.ElectrificationState;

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
    public MoverHand moverHand;
    public int splitGeneration;
    public int splitsUsed;
    public double splitCooldownSeconds;
    public double kinematicsAgeSeconds;
    public StormRotation.Snapshot rotation;
    public StormKinematics.Snapshot kinematics;
    public final Tornadogenesis.Snapshot genesis;
    public final ElectrificationState electrification;
    public final StormSubtype supercellSubtype;
    public final double anvil01;
    public final double outflow01;
    public final double overshootingTop01;
    public final double updraft01;
    public final double coldPoolCoupling01;
    public final double precipitationEfficiency01;
    public final double hailSizeMm;
    public final double organizationCoupling01;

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
            instability,
            null,
            null,
            MoverHand.NONE,
            0,
            0,
            0.0D,
            0.0D,
            new StormRotation().snapshot(),
            null);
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
            instability,
            evolution,
            condensate,
            MoverHand.NONE,
            0,
            0,
            0.0D,
            0.0D,
            new StormRotation().snapshot(),
            null);
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds,
        double instability, StormEvolution.Snapshot evolution, CondensateBudget.Snapshot condensate,
        MoverHand moverHand, int splitGeneration, int splitsUsed, double splitCooldownSeconds,
        double kinematicsAgeSeconds, StormRotation.Snapshot rotation, StormKinematics.Snapshot kinematics) {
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
            instability,
            evolution,
            condensate,
            moverHand,
            splitGeneration,
            splitsUsed,
            splitCooldownSeconds,
            kinematicsAgeSeconds,
            rotation,
            kinematics,
            Tornadogenesis.Snapshot.fresh());
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds,
        double instability, StormEvolution.Snapshot evolution, CondensateBudget.Snapshot condensate,
        MoverHand moverHand, int splitGeneration, int splitsUsed, double splitCooldownSeconds,
        double kinematicsAgeSeconds, StormRotation.Snapshot rotation, StormKinematics.Snapshot kinematics,
        Tornadogenesis.Snapshot genesis) {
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
            instability,
            evolution,
            condensate,
            moverHand,
            splitGeneration,
            splitsUsed,
            splitCooldownSeconds,
            kinematicsAgeSeconds,
            rotation,
            kinematics,
            genesis,
            ElectrificationState.initial());
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds,
        double instability, StormEvolution.Snapshot evolution, CondensateBudget.Snapshot condensate,
        MoverHand moverHand, int splitGeneration, int splitsUsed, double splitCooldownSeconds,
        double kinematicsAgeSeconds, StormRotation.Snapshot rotation, StormKinematics.Snapshot kinematics,
        Tornadogenesis.Snapshot genesis, ElectrificationState electrification) {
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
            instability,
            evolution,
            condensate,
            moverHand,
            splitGeneration,
            splitsUsed,
            splitCooldownSeconds,
            kinematicsAgeSeconds,
            rotation,
            kinematics,
            genesis,
            electrification,
            StormSubtype.NONE,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D);
    }

    public StormSnapshot(long id, StormMode mode, double x, double z, double vxBlocksPerSecond,
        double vzBlocksPerSecond, double windXMps, double windZMps, double ageSeconds, double lifetimeSeconds,
        double targetRadiusMeters, double peakIntensity, double radiusMeters, double intensity, double moisture,
        double phaseOffset, PrecipitationType precipitationType, LifecycleStage stage, int mergeCount, boolean active,
        long mergedIntoId, double lowMoistureSeconds, boolean dryDissipationStarted, double offscreenSeconds,
        double instability, StormEvolution.Snapshot evolution, CondensateBudget.Snapshot condensate,
        MoverHand moverHand, int splitGeneration, int splitsUsed, double splitCooldownSeconds,
        double kinematicsAgeSeconds, StormRotation.Snapshot rotation, StormKinematics.Snapshot kinematics,
        Tornadogenesis.Snapshot genesis, ElectrificationState electrification, StormSubtype supercellSubtype,
        double anvil01, double outflow01, double overshootingTop01, double updraft01, double coldPoolCoupling01,
        double precipitationEfficiency01, double hailSizeMm, double organizationCoupling01) {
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
        this.evolution = evolution == null ? new StormEvolution(mode).snapshot() : evolution;
        this.condensate = condensate == null ? new CondensateBudget().snapshot() : condensate;
        this.moverHand = moverHand == null ? MoverHand.NONE : moverHand;
        this.splitGeneration = Math.max(0, splitGeneration);
        this.splitsUsed = Math.max(0, splitsUsed);
        this.splitCooldownSeconds = Double.isFinite(splitCooldownSeconds) && splitCooldownSeconds > 0.0D
            ? splitCooldownSeconds
            : 0.0D;
        this.kinematicsAgeSeconds = Double.isFinite(kinematicsAgeSeconds) && kinematicsAgeSeconds > 0.0D
            ? kinematicsAgeSeconds
            : 0.0D;
        this.rotation = rotation;
        this.kinematics = kinematics;
        this.genesis = genesis == null ? Tornadogenesis.Snapshot.fresh() : genesis;
        this.electrification = electrification == null ? ElectrificationState.initial() : electrification;
        this.supercellSubtype = supercellSubtype == null ? StormSubtype.NONE : supercellSubtype;
        this.anvil01 = clamp01(anvil01);
        this.outflow01 = clamp01(outflow01);
        this.overshootingTop01 = clamp01(overshootingTop01);
        this.updraft01 = clamp01(updraft01);
        this.coldPoolCoupling01 = clamp01(coldPoolCoupling01);
        this.precipitationEfficiency01 = clamp01(precipitationEfficiency01);
        this.hailSizeMm = Math.max(0.0D, Math.min(200.0D, Double.isFinite(hailSizeMm) ? hailSizeMm : 0.0D));
        this.organizationCoupling01 = clamp01(organizationCoupling01);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }
}
