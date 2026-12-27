package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import com.mrfuzzihead.fuzziweatherplus.weather.lightning.ElectrificationState;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningFlashRequest;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningModel;

/**
 * One convective cell with a smooth, moving influence field.
 *
 * <p>
 * This is a prototype state machine, not a full cloud model. Lifecycle duration comes from the profile; growth,
 * shrink and intensity pulses are DESIGN curves chosen to exercise the field and merge contracts. Instability,
 * cold-pool outflow and moisture cutoff are present; shear, rotation, microphysics and a full updraft are not.
 * </p>
 */
public final class Storm {

    private final long id;
    // Volatile: lock-free readers (WeatherField sampling, WeatherTruth and samplers) observe these while the
    // synchronized simulation tick mutates them. Volatile prevents stale reads and torn double writes.
    private volatile StormProfile profile;
    private volatile StormEvolution evolution;
    private final CondensateBudget condensate = new CondensateBudget();
    private final double phaseOffset;
    private final double coreFraction;
    private volatile PrecipitationType precipitationType;

    private volatile double x;
    private volatile double z;
    private volatile double vxBlocksPerSecond;
    private volatile double vzBlocksPerSecond;
    private volatile double windXMps;
    private volatile double windZMps;
    private volatile double ageSeconds;
    private volatile double lifetimeSeconds;
    private volatile double targetRadiusMeters;
    private volatile double peakIntensity;
    private volatile double radiusMeters;
    private volatile double intensity;
    private volatile double moisture;
    private volatile LifecycleStage stage;
    private volatile int mergeCount;
    private volatile boolean active = true;
    private volatile long mergedIntoId = -1L;
    private volatile double lowMoistureSeconds;
    private volatile boolean dryDissipationStarted;
    private volatile double offscreenSeconds;
    private volatile double instability = 0.5D;
    private volatile double instabilityWeight = 0.5D;
    private volatile double elongation;
    private volatile double orientationRadians;
    private volatile double hailIntensity;
    private volatile ElectrificationState electrification = ElectrificationState.initial();
    private volatile StormKinematics kinematics = StormKinematics.legacy(WindVector.ZERO);
    private volatile double kinematicsAgeSeconds;
    private volatile StormRotation rotation = new StormRotation();
    private volatile MoverHand moverHand = MoverHand.NONE;
    private volatile int splitGeneration;
    private volatile int splitsUsed;
    private volatile double splitCooldownSeconds;
    private volatile SupercellSplitPolicy.Decision pendingSplitDecision;
    private volatile Tornadogenesis genesis = new Tornadogenesis();
    private volatile StormSubtype supercellSubtype = StormSubtype.NONE;
    private volatile double anvil01;
    private volatile double outflow01;
    private volatile double overshootingTop01;
    private volatile double updraft01;
    private volatile double coldPoolCoupling01;
    private volatile double precipitationEfficiency01;
    private volatile double hailSizeMm;
    private volatile double organizationCoupling01;
    private volatile double climatologyMotionX;
    private volatile double climatologyMotionZ;
    private volatile boolean climatologyMotionActive;

    Storm(long id, StormProfile profile, double x, double z, double lifetimeSeconds, double peakIntensity,
        double targetRadiusMeters, double moisture, double phaseOffset, double coreFraction) {
        this(
            id,
            profile,
            x,
            z,
            lifetimeSeconds,
            peakIntensity,
            targetRadiusMeters,
            moisture,
            phaseOffset,
            coreFraction,
            PrecipitationType.RAIN);
    }

    Storm(long id, StormProfile profile, double x, double z, double lifetimeSeconds, double peakIntensity,
        double targetRadiusMeters, double moisture, double phaseOffset, double coreFraction,
        PrecipitationType precipitationType) {
        this.id = id;
        this.profile = profile;
        this.evolution = new StormEvolution(profile.mode());
        this.x = x;
        this.z = z;
        this.lifetimeSeconds = lifetimeSeconds;
        this.peakIntensity = peakIntensity;
        this.targetRadiusMeters = targetRadiusMeters;
        this.moisture = clamp(moisture);
        this.phaseOffset = phaseOffset;
        this.coreFraction = coreFraction;
        this.precipitationType = precipitationType == null ? PrecipitationType.RAIN : precipitationType;
        this.elongation = elongationFor(profile.mode());
        this.stage = LifecycleStage.FORMING;
        updateAppearance();
    }

    /** Advances one integration step. The simulation supplies small steps so large tick batches remain stable. */
    void tick(double dtSeconds, StormEnvironment environment, SimulationConfig config) {
        tick(dtSeconds, environment, config, 0.0D);
    }

    void tick(double dtSeconds, StormEnvironment environment, SimulationConfig config, double coldPool01) {
        tick(dtSeconds, environment, config, coldPool01, LightningConfig.defaults());
    }

    void tick(double dtSeconds, StormEnvironment environment, SimulationConfig config, double coldPool01,
        LightningConfig lightningConfig) {
        tick(dtSeconds, environment, config, coldPool01, lightningConfig, StormFidelityConfig.defaults());
    }

    void tick(double dtSeconds, StormEnvironment environment, SimulationConfig config, double coldPool01,
        LightningConfig lightningConfig, StormFidelityConfig fidelityConfig) {
        if (!active || dtSeconds <= 0.0D) return;
        if (lightningConfig == null) lightningConfig = LightningConfig.defaults();

        ageSeconds += dtSeconds;
        if (ageSeconds >= lifetimeSeconds) {
            active = false;
            stage = LifecycleStage.DISSIPATING;
            intensity = 0.0D;
            radiusMeters = 0.0D;
            electrification = ElectrificationState.inactive();
            return;
        }

        instability = clamp(environment.instabilityAt(x, z, ageSeconds));
        windXMps = environment.windXMps(x, z, ageSeconds);
        windZMps = environment.windZMps(x, z, ageSeconds);
        boolean dynamicsEnabled = config.supercellDynamicsEnabled() && environment.hasVerticalWindProfile();
        WindVector surfaceFallback = new WindVector(windXMps, windZMps);
        if (dynamicsEnabled) {
            kinematicsAgeSeconds += dtSeconds;
            if (kinematics == null || !kinematics.available()
                || kinematicsAgeSeconds >= config.kinematicsRefreshSeconds()) {
                kinematics = StormKinematics.compute(
                    environment.windProfileAt(x, z, ageSeconds),
                    surfaceFallback,
                    config.bunkersDeviationMps());
                kinematicsAgeSeconds = 0.0D;
            }
        } else {
            kinematics = StormKinematics.legacy(surfaceFallback);
            kinematicsAgeSeconds = 0.0D;
        }

        double windLengthForDensity = Math.hypot(windXMps, windZMps);
        boolean dynamicsAvailable = dynamicsEnabled && kinematics != null && kinematics.available();
        boolean bunkersSupercell = mode() == StormMode.SUPERCELL && dynamicsAvailable && moverHand != MoverHand.NONE;
        double targetVx;
        double targetVz;
        if (bunkersSupercell) {
            WindVector stormMotion = moverHand == MoverHand.LEFT ? kinematics.bunkersLeftMover()
                : kinematics.bunkersRightMover();
            targetVx = stormMotion.x * config.motionScale();
            targetVz = stormMotion.z * config.motionScale();
        } else {
            double densityBoost = (mode() == StormMode.BOW_ECHO || mode() == StormMode.MCS
                || mode() == StormMode.SQUALL_LINE)
                    ? evolution.densityCurrentSpeedMps() * 0.08D * (windLengthForDensity > 1.0E-6D ? 1.0D : 0.0D)
                    : 0.0D;
            targetVx = (windXMps
                + (windLengthForDensity > 1.0E-6D ? windXMps / windLengthForDensity * densityBoost : 0.0D))
                * config.motionScale();
            targetVz = (windZMps
                + (windLengthForDensity > 1.0E-6D ? windZMps / windLengthForDensity * densityBoost : 0.0D))
                * config.motionScale();
        }
        if (climatologyMotionActive) {
            targetVx = targetVx * 0.75D + climatologyMotionX * 0.25D;
            targetVz = targetVz * 0.75D + climatologyMotionZ * 0.25D;
        }
        double targetSpeed = Math.hypot(targetVx, targetVz);
        if (targetSpeed > config.maxMotionBlocksPerSecond()) {
            double scale = config.maxMotionBlocksPerSecond() / targetSpeed;
            targetVx *= scale;
            targetVz *= scale;
        }
        vxBlocksPerSecond = targetVx;
        vzBlocksPerSecond = targetVz;
        if (bunkersSupercell) {
            orientationRadians = Math.atan2(targetVz, targetVx) + Math.PI * 0.5D;
        } else if (mode() != StormMode.SINGLE_CELL) {
            orientationRadians = Math.atan2(windZMps, windXMps) + Math.PI * 0.5D;
        }
        x += vxBlocksPerSecond * dtSeconds;
        z += vzBlocksPerSecond * dtSeconds;

        double supply = environment.moistureSupplyAt(x, z, ageSeconds);
        double demand = config.moistureConsumptionFactor() * intensity;
        double netMoisture = supply - demand;
        moisture = clamp(moisture + netMoisture * dtSeconds / config.moistureRelaxationSeconds());
        environment.consumeMoistureAt(x, z, ageSeconds, demand * dtSeconds / config.moistureRelaxationSeconds());
        precipitationType = PrecipitationType.fromTemperature(environment.temperatureAt(x, z, ageSeconds));

        // ASSUMPTION: a storm that stays below the moisture floor for 60 s collapses its remaining lifetime
        // into a short dissipation tail. This gives moisture a real termination role instead of only scaling size.
        if (stage != LifecycleStage.FORMING && moisture < 0.15D) {
            lowMoistureSeconds += dtSeconds;
            if (lowMoistureSeconds >= 60.0D && !dryDissipationStarted) {
                dryDissipationStarted = true;
                lifetimeSeconds = Math.min(lifetimeSeconds, ageSeconds + 120.0D);
            }
        } else {
            lowMoistureSeconds = 0.0D;
        }

        updateAppearance();
        double cape = environment.capeJPerKg(x, z, ageSeconds);
        double shear = environment.bulkShearMps(x, z, ageSeconds);
        double intensity01 = clamp(intensity);
        double precipitation01 = clamp(
            Math.max(precipitationRate01(), Math.max(intensity01, condensate.precipitationFlux())));
        MoverHand favoredHand = moverHand != MoverHand.NONE ? moverHand
            : (kinematics == null ? MoverHand.NONE : kinematics.preferredHand());
        double srh0to1 = kinematics == null ? 0.0D : kinematics.srh01ForHand(favoredHand);
        double srh0to3 = kinematics == null ? 0.0D : kinematics.srh03ForHand(favoredHand);
        boolean evolved = evolution.update(
            dtSeconds,
            new StormEvolution.EvolutionInput(
                cape,
                shear,
                moisture,
                environment.frontLiftAt(x, z, ageSeconds),
                coldPool01,
                condensate.downdraft01(),
                condensate.precipitationFlux(),
                (float) intensity01,
                stage,
                dynamicsAvailable,
                kinematics == null ? 0.0D : kinematics.directionalShearDegrees(),
                srh0to1,
                srh0to3,
                rotation == null ? 0.0D : rotation.occlusion01()));
        if (evolved) applyEvolutionMode();
        if (mode() == StormMode.SUPERCELL && dynamicsAvailable) {
            if (moverHand == MoverHand.NONE) {
                MoverHand preferred = kinematics.preferredHand();
                if (preferred != null && preferred != MoverHand.NONE) moverHand = preferred;
            }
        } else {
            moverHand = MoverHand.NONE;
            pendingSplitDecision = null;
        }
        condensate.update(dtSeconds, Math.max(0.25D, intensity01), moisture, 1.0D - moisture);
        if (rotation == null) rotation = new StormRotation();
        boolean rotatingSupercell = mode() == StormMode.SUPERCELL && dynamicsAvailable;
        rotation.update(
            dtSeconds,
            new StormRotation.Input(
                rotatingSupercell,
                moverHand,
                cape,
                shear,
                moisture,
                coldPool01,
                condensate.downdraft01(),
                precipitation01,
                intensity01,
                radiusMeters,
                stage,
                kinematics,
                config.maxMesocycloneRadiusMeters()));
        if (splitCooldownSeconds > 0.0D) {
            splitCooldownSeconds = Math.max(0.0D, splitCooldownSeconds - dtSeconds);
        }
        if (dynamicsAvailable && mode() == StormMode.SUPERCELL
            && pendingSplitDecision == null
            && rotation != null
            && kinematics != null
            && kinematics.available()) {
            SupercellSplitPolicy.Decision decision = SupercellSplitPolicy.evaluate(
                dynamicsAvailable,
                mode(),
                rotation,
                kinematics,
                moverHand,
                stage,
                ageSeconds,
                remainingSeconds(),
                precipitation01,
                coldPool01,
                splitCooldownSeconds,
                splitGeneration,
                config.maxSplitGeneration(),
                splitsUsed,
                config.maxSplitsPerStorm());
            pendingSplitDecision = decision != null && decision.eligible() ? decision : null;
        }
        evolution.recordMotion(dtSeconds, mode() == StormMode.BOW_ECHO || mode() == StormMode.MCS);
        updateAppearance();
        applyConvectiveFidelity(dtSeconds, fidelityConfig, environment, coldPool01);
        updateSevereWeather(dtSeconds, lightningConfig, environment, coldPool01);
    }

    private void applyConvectiveFidelity(double dtSeconds, StormFidelityConfig cfg, StormEnvironment environment,
        double coldPool01) {
        if (cfg == null || !cfg.enabled) return;
        double moisture01 = clamp01(moisture);
        if (mode() == StormMode.SUPERCELL) {
            if (moisture01 <= cfg.lpMoistureMax01) supercellSubtype = StormSubtype.LP;
            else if (moisture01 >= cfg.hpMoistureMin01) supercellSubtype = StormSubtype.HP;
            else supercellSubtype = StormSubtype.CLASSIC;
        } else {
            supercellSubtype = StormSubtype.NONE;
        }
        double intensity01 = clamp01(intensity);
        double pool = clamp01(coldPool01);
        double subtypeColdFactor = supercellSubtype == StormSubtype.HP ? 1.25D
            : (supercellSubtype == StormSubtype.LP ? 0.60D : 1.0D);
        coldPoolCoupling01 = clamp01(cfg.coldPoolUpdraftCouplingGain * pool * subtypeColdFactor);
        updraft01 = clamp01(
            (0.35D + 0.65D * intensity01) * (supercellSubtype == StormSubtype.LP ? 1.10D : 1.0D)
                - 0.20D * coldPoolCoupling01);
        double anvilBase;
        double outflowBase;
        double precipBase;
        double hailFactor;
        double overshootFactor;
        double subtypeIntensityFactor;
        switch (supercellSubtype) {
            case LP:
                anvilBase = 0.42D + 0.48D * intensity01;
                outflowBase = 0.18D + 0.26D * intensity01;
                precipBase = 0.35D + 0.25D * intensity01;
                hailFactor = 1.80D;
                overshootFactor = 1.60D;
                subtypeIntensityFactor = 1.04D;
                break;
            case HP:
                anvilBase = 0.16D + 0.28D * intensity01;
                outflowBase = 0.48D + 0.42D * intensity01;
                precipBase = 0.72D + 0.24D * intensity01;
                hailFactor = 0.62D;
                overshootFactor = 0.55D;
                subtypeIntensityFactor = 1.05D;
                break;
            case CLASSIC:
                anvilBase = 0.30D + 0.38D * intensity01;
                outflowBase = 0.32D + 0.34D * intensity01;
                precipBase = 0.55D + 0.28D * intensity01;
                hailFactor = 1.0D;
                overshootFactor = 1.0D;
                subtypeIntensityFactor = 1.0D;
                break;
            default:
                if (mode() == StormMode.BOW_ECHO || mode() == StormMode.MCS || mode() == StormMode.SQUALL_LINE) {
                    anvilBase = 0.38D + 0.38D * intensity01;
                    outflowBase = 0.50D + 0.38D * intensity01;
                    precipBase = 0.62D + 0.28D * intensity01;
                    hailFactor = 0.72D;
                    overshootFactor = 0.70D;
                    subtypeIntensityFactor = 1.03D;
                } else if (mode() == StormMode.MULTICELL) {
                    anvilBase = 0.22D + 0.30D * intensity01;
                    outflowBase = 0.26D + 0.28D * intensity01;
                    precipBase = 0.45D + 0.25D * intensity01;
                    hailFactor = 0.65D;
                    overshootFactor = 0.60D;
                    subtypeIntensityFactor = 1.0D;
                } else {
                    anvilBase = 0.10D + 0.22D * intensity01;
                    outflowBase = 0.14D + 0.20D * intensity01;
                    precipBase = 0.35D + 0.25D * intensity01;
                    hailFactor = 0.50D;
                    overshootFactor = 0.45D;
                    subtypeIntensityFactor = 1.0D;
                }
                break;
        }
        double precipFactor = supercellSubtype == StormSubtype.LP ? cfg.lpPrecipitationEfficiencyFactor
            : (supercellSubtype == StormSubtype.HP ? cfg.hpPrecipitationEfficiencyFactor
                : (supercellSubtype == StormSubtype.CLASSIC ? cfg.classicPrecipitationEfficiencyFactor : 1.0D));
        anvil01 = clamp01(anvilBase * (0.5D + cfg.anvilGain));
        outflow01 = clamp01(outflowBase * (0.5D + cfg.outflowGain) + 0.12D * coldPoolCoupling01);
        precipitationEfficiency01 = clamp01(precipBase * precipFactor);
        overshootingTop01 = clamp01(
            Math.max(0.0D, (intensity01 - 0.30D) / 0.70D) * overshootFactor * (0.80D + 0.20D * instability));
        hailSizeMm = Math.min(
            200.0D,
            cfg.maxHailDiameterMm * cfg.hailSizeGain * hailFactor * (0.15D + 0.85D * clamp01(hailIntensity)));
        if (supercellSubtype.isSupercellSubtype()) {
            double coldPenalty = Math.min(0.15D, 0.25D * coldPoolCoupling01);
            intensity = clamp01(intensity * subtypeIntensityFactor * (1.0D - coldPenalty));
        } else {
            intensity = clamp01(
                intensity * subtypeIntensityFactor * (1.0D - Math.min(0.10D, 0.15D * coldPoolCoupling01)));
        }
        double orgGain = mode() == StormMode.BOW_ECHO || mode() == StormMode.MCS || mode() == StormMode.SQUALL_LINE
            ? cfg.mcsBowOrganizationGain
            : cfg.mcsBowOrganizationGain * 0.35D;
        environmentCoupling(orgGain, pool);
        organizationCoupling01 = clamp01(orgGain * (0.40D + 0.60D * pool) * (0.60D + 0.40D * outflow01));
        if (environment != null) {
            // Keep anvil/outflow fields responsive to environment moisture/instability; bounded deterministic.
            double envMoisture = clamp01(environment.moistureSupplyAt(x, z, ageSeconds));
            anvil01 = clamp01(anvil01 * (0.75D + 0.25D * envMoisture));
            outflow01 = clamp01(outflow01 * (0.85D + 0.15D * clamp01(environment.moistureSupplyAt(x, z, ageSeconds))));
        }
    }

    private void environmentCoupling(double orgGain, double pool) {
        evolution.applyFidelityCoupling(orgGain, pool, outflow01, anvil01);
    }

    void applyClimatologyMotion(double preferredX, double preferredZ) {
        if (Double.isFinite(preferredX) && Double.isFinite(preferredZ)) {
            climatologyMotionX = Math.max(-80.0D, Math.min(80.0D, preferredX));
            climatologyMotionZ = Math.max(-80.0D, Math.min(80.0D, preferredZ));
            climatologyMotionActive = true;
        } else {
            climatologyMotionActive = false;
        }
    }

    void prepareFidelityAtSpawn(StormEnvironment environment, StormFidelityConfig fidelityConfig,
        StormSubtype requestedSubtype) {
        if (fidelityConfig == null || !fidelityConfig.enabled) return;
        if (mode() == StormMode.SUPERCELL) {
            if (requestedSubtype != null && requestedSubtype.isSupercellSubtype()) {
                supercellSubtype = requestedSubtype;
            } else if (clamp01(moisture) <= fidelityConfig.lpMoistureMax01) {
                supercellSubtype = StormSubtype.LP;
            } else if (clamp01(moisture) >= fidelityConfig.hpMoistureMin01) {
                supercellSubtype = StormSubtype.HP;
            } else {
                supercellSubtype = StormSubtype.CLASSIC;
            }
        } else {
            supercellSubtype = StormSubtype.NONE;
        }
        applyConvectiveFidelity(0.0D, fidelityConfig, environment, 0.0D);
    }

    public StormSubtype supercellSubtype() {
        return supercellSubtype;
    }

    public double anvil01() {
        return anvil01;
    }

    public double outflow01() {
        return outflow01;
    }

    public double overshootingTop01() {
        return overshootingTop01;
    }

    public double updraft01() {
        return updraft01;
    }

    public double coldPoolCoupling01() {
        return coldPoolCoupling01;
    }

    public double precipitationEfficiency01() {
        return precipitationEfficiency01;
    }

    public double hailSizeMm() {
        return hailSizeMm;
    }

    public double organizationCoupling01() {
        return organizationCoupling01;
    }

    public boolean climatologyMotionActive() {
        return climatologyMotionActive;
    }

    public double climatologyMotionX() {
        return climatologyMotionX;
    }

    public double climatologyMotionZ() {
        return climatologyMotionZ;
    }

    private void applyEvolutionMode() {
        StormMode next = evolution.mode();
        if (next == profile.mode()) return;
        profile = StormProfile.forMode(next);
        elongation = elongationFor(next);
        targetRadiusMeters = Math
            .min(profile.maxRadiusMeters(), Math.max(targetRadiusMeters, profile.minRadiusMeters() * 0.85D));
        peakIntensity = Math.max(peakIntensity, profile.minPeakIntensity() * 0.85D);
    }

    private static double elongationFor(StormMode mode) {
        if (mode == StormMode.BOW_ECHO || mode == StormMode.MCS || mode == StormMode.SQUALL_LINE) return 2.6D;
        if (mode == StormMode.MULTICELL) return 1.35D;
        return 1.0D;
    }

    /**
     * Seeds the supercell kinematics and (when requested) a debug mature rotation state at spawn time.
     * Environments without a usable vertical wind profile keep the legacy zero/NONE semantics.
     */
    void initializeSupercellDynamics(StormEnvironment environment, SimulationConfig config, boolean seedMature) {
        if (environment == null || config == null) return;
        pendingSplitDecision = null;
        boolean dynamicsEnabled = mode() == StormMode.SUPERCELL && config.supercellDynamicsEnabled()
            && environment.hasVerticalWindProfile();
        if (dynamicsEnabled) {
            WindVector surfaceFallback = new WindVector(
                environment.windXMps(x, z, ageSeconds),
                environment.windZMps(x, z, ageSeconds));
            kinematics = StormKinematics
                .compute(environment.windProfileAt(x, z, ageSeconds), surfaceFallback, config.bunkersDeviationMps());
            kinematicsAgeSeconds = 0.0D;
            if (kinematics.available()) {
                MoverHand preferred = kinematics.preferredHand();
                if (preferred != null && preferred != MoverHand.NONE) moverHand = preferred;
                if (seedMature && (rotation == null || rotation.strength() <= 0.0D)) {
                    seedMatureRotation(config);
                }
            }
        } else {
            kinematics = StormKinematics.legacy(WindVector.ZERO);
            kinematicsAgeSeconds = 0.0D;
            moverHand = MoverHand.NONE;
        }
    }

    private void seedMatureRotation(SimulationConfig config) {
        double maxRadius = Math.min(
            StormRotation.MAX_MESOCYCLONE_RADIUS_METERS,
            Math.max(StormRotation.MIN_MESOCYCLONE_RADIUS_METERS, config.maxMesocycloneRadiusMeters()));
        double radius = clampRange(targetRadiusMeters * 0.40D, StormRotation.MIN_MESOCYCLONE_RADIUS_METERS, maxRadius);
        rotation = StormRotation.fromSnapshot(
            new StormRotation.Snapshot(
                StormRotation.Stage.MATURE,
                0.55D,
                radius,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                30.0D,
                60.0D,
                0));
    }

    SupercellSplitPolicy.Decision peekPendingSplit() {
        return pendingSplitDecision;
    }

    /** Returns and clears the pending split decision, if any. */
    SupercellSplitPolicy.Decision consumePendingSplit() {
        SupercellSplitPolicy.Decision decision = pendingSplitDecision;
        pendingSplitDecision = null;
        return decision;
    }

    void commitSplit(MoverHand favored, SimulationConfig config) {
        if (favored != null && favored != MoverHand.NONE) moverHand = favored;
        splitsUsed = Math.max(0, splitsUsed) + 1;
        splitCooldownSeconds = config == null ? 0.0D : Math.max(0.0D, config.splitCooldownSeconds());
        pendingSplitDecision = null;
    }

    void denySplit(SimulationConfig config) {
        splitCooldownSeconds = config == null ? 0.0D : Math.max(0.0D, config.splitCooldownSeconds());
        pendingSplitDecision = null;
    }

    /** Creates an opposite-handed SUPERCELL child inheriting the parent's lifecycle and environment budget. */
    static Storm createSplitChild(long childId, Storm parent, MoverHand childHand, double x, double z,
        SimulationConfig config) {
        if (parent == null) throw new IllegalArgumentException("parent");
        if (config == null) throw new IllegalArgumentException("config");
        Storm child = new Storm(
            childId,
            StormProfile.forMode(StormMode.SUPERCELL),
            x,
            z,
            Math.max(60.0D, parent.remainingSeconds()),
            parent.peakIntensity,
            parent.targetRadiusMeters,
            parent.moisture,
            parent.phaseOffset,
            config.coreFraction(),
            parent.precipitationType);
        child.instability = parent.instability;
        child.instabilityWeight = parent.instabilityWeight;
        child.evolution = new StormEvolution(StormMode.SUPERCELL);
        child.rotation = StormRotation.fromSplit(parent.rotation, StormRotation.DEFAULT_SPLIT_STRENGTH_SCALE);
        child.genesis = Tornadogenesis.fromSplit(parent.genesis);
        child.moverHand = childHand == null ? MoverHand.NONE : childHand;
        child.splitGeneration = Math.max(0, parent.splitGeneration + 1);
        child.splitsUsed = 0;
        child.splitCooldownSeconds = 0.0D;
        child.pendingSplitDecision = null;
        if (parent.kinematics != null) {
            child.kinematics = parent.kinematics;
        } else {
            child.kinematics = StormKinematics.legacy(new WindVector(parent.windXMps, parent.windZMps));
        }
        child.kinematicsAgeSeconds = config.kinematicsRefreshSeconds();
        child.supercellSubtype = parent.supercellSubtype;
        child.anvil01 = parent.anvil01;
        child.outflow01 = parent.outflow01;
        child.overshootingTop01 = parent.overshootingTop01;
        child.updraft01 = parent.updraft01;
        child.coldPoolCoupling01 = parent.coldPoolCoupling01;
        child.precipitationEfficiency01 = parent.precipitationEfficiency01;
        child.hailSizeMm = parent.hailSizeMm;
        child.organizationCoupling01 = parent.organizationCoupling01;
        child.climatologyMotionX = parent.climatologyMotionX;
        child.climatologyMotionZ = parent.climatologyMotionZ;
        child.climatologyMotionActive = parent.climatologyMotionActive;
        child.applyEvolutionMode();
        return child;
    }

    /**
     * Outflow from another storm cuts the low-level inflow, removes moisture, and can collapse the remaining
     * lifetime when the overlap is strong enough.
     */
    void applyOutflowCutoff(double outflow01, double dtSeconds, double moisturePerSecond, double collapseThreshold01,
        double collapseSeconds) {
        if (!active || dtSeconds <= 0.0D || outflow01 <= 0.0D) return;
        if (moisturePerSecond > 0.0D) {
            moisture = clamp(moisture - outflow01 * moisturePerSecond * dtSeconds);
        }
        if (outflow01 >= collapseThreshold01 && collapseSeconds > 0.0D) {
            lifetimeSeconds = Math.min(lifetimeSeconds, ageSeconds + collapseSeconds);
        }
    }

    /** Absorbs another active storm, weighted by current influence mass. */
    void absorb(Storm other, SimulationConfig config) {
        if (!other.active || other == this) return;

        double massThis = Math.max(1.0E-6D, radiusMeters * radiusMeters * intensity);
        double massOther = Math.max(1.0E-6D, other.radiusMeters * other.radiusMeters * other.intensity);
        double totalMass = massThis + massOther;

        x = (x * massThis + other.x * massOther) / totalMass;
        z = (z * massThis + other.z * massOther) / totalMass;
        vxBlocksPerSecond = (vxBlocksPerSecond * massThis + other.vxBlocksPerSecond * massOther) / totalMass;
        vzBlocksPerSecond = (vzBlocksPerSecond * massThis + other.vzBlocksPerSecond * massOther) / totalMass;
        windXMps = (windXMps * massThis + other.windXMps * massOther) / totalMass;
        windZMps = (windZMps * massThis + other.windZMps * massOther) / totalMass;

        // Keep the merged system at the more advanced phase. A dissipating storm must not absorb a young cell
        // and jump back to a mature stage (which would look like an intensity/reset pop in the field).
        double phaseThis = phase();
        double phaseOther = other.phase();
        double mergedPhase = Math.max(phaseThis, phaseOther);
        if (mergedPhase > 1.0E-6D) {
            lifetimeSeconds = Math.max(lifetimeSeconds, Math.max(ageSeconds + 1.0D, ageSeconds / mergedPhase));
        }

        targetRadiusMeters = Math.min(
            profile.maxRadiusMeters(),
            Math.sqrt(targetRadiusMeters * targetRadiusMeters + other.targetRadiusMeters * other.targetRadiusMeters));
        peakIntensity = clamp(
            Math.max(peakIntensity, other.peakIntensity) + 0.05D * Math.min(peakIntensity, other.peakIntensity));
        radiusMeters = Math.min(
            profile.maxRadiusMeters(),
            Math.sqrt(radiusMeters * radiusMeters + other.radiusMeters * other.radiusMeters));
        intensity = clamp(Math.max(intensity, other.intensity) + 0.05D * Math.min(intensity, other.intensity));
        moisture = clamp((moisture * massThis + other.moisture * massOther) / totalMass);
        mergeCount += other.mergeCount + 1;

        if (other.rotation != null && (rotation == null || other.rotation.strength() > rotation.strength())) {
            if (rotation == null) rotation = new StormRotation();
            rotation.adopt(other.rotation);
        }
        if (moverHand == MoverHand.NONE && other.moverHand != null && other.moverHand != MoverHand.NONE) {
            moverHand = other.moverHand;
        }
        if (genesis == null) genesis = new Tornadogenesis();
        genesis.merge(other.genesis);
        electrification = ElectrificationState.merge(electrification, other.electrification);
        splitGeneration = Math.min(splitGeneration, other.splitGeneration);
        splitsUsed = Math.max(splitsUsed, other.splitsUsed);
        splitCooldownSeconds = Math.max(splitCooldownSeconds, other.splitCooldownSeconds);
        pendingSplitDecision = null;
        kinematicsAgeSeconds = Math.max(kinematicsAgeSeconds, config.kinematicsRefreshSeconds());
        other.deactivate(id);
    }

    private void updateAppearance() {
        double phase = phase();
        double formingEnd = profile.formingEndFraction();
        double matureEnd = Math.min(0.98D, profile.matureEndFraction());

        if (phase < formingEnd) {
            stage = LifecycleStage.FORMING;
        } else if (phase < matureEnd) {
            stage = LifecycleStage.MATURE;
        } else {
            stage = LifecycleStage.DISSIPATING;
        }

        double moistureFactor = 0.55D + 0.45D * moisture;
        double instabilityFactor = 0.75D + instabilityWeight * instability;
        double radiusBase;
        double intensityBase;
        if (stage == LifecycleStage.FORMING) {
            double u = phase / formingEnd;
            radiusBase = targetRadiusMeters * (0.25D + 0.75D * smoothstep(u));
            intensityBase = peakIntensity * smoothstep(u);
        } else if (stage == LifecycleStage.MATURE) {
            double u = (phase - formingEnd) / Math.max(1.0E-6D, matureEnd - formingEnd);
            double radiusPulse = Math.sin(2.0D * Math.PI * 2.0D * u + phaseOffset);
            double intensityPulse = Math.sin(2.0D * Math.PI * 3.0D * u + phaseOffset * 1.7D);
            radiusBase = targetRadiusMeters * (1.0D + 0.10D * radiusPulse);
            intensityBase = peakIntensity * (0.90D + 0.10D * intensityPulse);
        } else {
            double u = (phase - matureEnd) / Math.max(1.0E-6D, 1.0D - matureEnd);
            radiusBase = targetRadiusMeters * (1.0D - smoothstep(u));
            intensityBase = peakIntensity * (1.0D - smoothstep(u));
        }

        radiusMeters = clampRange(radiusBase * moistureFactor * instabilityFactor, 0.0D, profile.maxRadiusMeters());
        double loadingFactor = 1.0D - 0.12D * condensate.loading01();
        intensity = clamp(intensityBase * moistureFactor * instabilityFactor * loadingFactor);
    }

    private void updateSevereWeather(double dtSeconds, LightningConfig lightningConfig, StormEnvironment environment,
        double coldPool01) {
        double updraft = clamp((intensity - 0.50D) / 0.50D);
        hailIntensity = clamp(
            updraft * (0.45D + 0.55D * instability)
                * (mode() == StormMode.SQUALL_LINE || mode() == StormMode.BOW_ECHO ? 0.9D : 1.0D));
        double graupelProxy = environment == null ? 0.0D : environment.graupelProxyAt(x, z, ageSeconds);
        electrification = LightningModel.update(
            electrification,
            new LightningModel.Input(
                active,
                stage,
                intensity,
                moisture,
                instability,
                hailIntensity,
                graupelProxy,
                coldPool01),
            lightningConfig,
            dtSeconds);
    }

    private static double smoothstep(double value) {
        double t = clamp(value);
        return t * t * (3.0D - 2.0D * t);
    }

    StormSnapshot snapshot() {
        return new StormSnapshot(
            id,
            profile.mode(),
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
            evolution.snapshot(),
            condensate.snapshot(),
            moverHand,
            splitGeneration,
            splitsUsed,
            splitCooldownSeconds,
            kinematicsAgeSeconds,
            rotation == null ? null : rotation.snapshot(),
            kinematics == null ? null : kinematics.snapshot(),
            genesis == null ? Tornadogenesis.Snapshot.fresh() : genesis.snapshot(),
            electrification == null ? ElectrificationState.initial() : electrification,
            supercellSubtype,
            anvil01,
            outflow01,
            overshootingTop01,
            updraft01,
            coldPoolCoupling01,
            precipitationEfficiency01,
            hailSizeMm,
            organizationCoupling01);
    }

    static Storm fromSnapshot(StormSnapshot snapshot, SimulationConfig config) {
        Storm storm = new Storm(
            snapshot.id,
            StormProfile.forMode(snapshot.mode),
            snapshot.x,
            snapshot.z,
            snapshot.lifetimeSeconds,
            snapshot.peakIntensity,
            snapshot.targetRadiusMeters,
            snapshot.moisture,
            snapshot.phaseOffset,
            config.coreFraction(),
            snapshot.precipitationType);
        storm.vxBlocksPerSecond = snapshot.vxBlocksPerSecond;
        storm.vzBlocksPerSecond = snapshot.vzBlocksPerSecond;
        storm.windXMps = snapshot.windXMps;
        storm.windZMps = snapshot.windZMps;
        storm.ageSeconds = snapshot.ageSeconds;
        storm.radiusMeters = snapshot.radiusMeters;
        storm.intensity = snapshot.intensity;
        storm.moisture = snapshot.moisture;
        storm.stage = snapshot.stage;
        storm.mergeCount = snapshot.mergeCount;
        storm.active = snapshot.active;
        storm.mergedIntoId = snapshot.mergedIntoId;
        storm.lowMoistureSeconds = snapshot.lowMoistureSeconds;
        storm.dryDissipationStarted = snapshot.dryDissipationStarted;
        storm.offscreenSeconds = snapshot.offscreenSeconds;
        storm.instability = snapshot.instability;
        if (snapshot.evolution != null) storm.evolution = StormEvolution.fromSnapshot(snapshot.evolution);
        if (snapshot.condensate != null) storm.condensate.restore(snapshot.condensate);
        storm.rotation = StormRotation.fromSnapshot(snapshot.rotation);
        if (snapshot.kinematics != null) {
            storm.kinematics = StormKinematics.fromSnapshot(snapshot.kinematics);
            storm.kinematicsAgeSeconds = Math.max(0.0D, snapshot.kinematicsAgeSeconds);
        } else {
            storm.kinematics = StormKinematics.legacy(new WindVector(snapshot.windXMps, snapshot.windZMps));
            storm.kinematicsAgeSeconds = config.kinematicsRefreshSeconds();
        }
        storm.moverHand = snapshot.moverHand == null ? MoverHand.NONE : snapshot.moverHand;
        storm.splitGeneration = Math.max(0, snapshot.splitGeneration);
        storm.splitsUsed = Math.max(0, snapshot.splitsUsed);
        storm.splitCooldownSeconds = Math.max(0.0D, snapshot.splitCooldownSeconds);
        storm.pendingSplitDecision = null;
        storm.genesis = Tornadogenesis.fromSnapshot(snapshot.genesis);
        storm.electrification = snapshot.electrification == null ? ElectrificationState.initial()
            : snapshot.electrification;
        storm.supercellSubtype = snapshot.supercellSubtype == null ? StormSubtype.NONE : snapshot.supercellSubtype;
        storm.anvil01 = clamp(snapshot.anvil01);
        storm.outflow01 = clamp(snapshot.outflow01);
        storm.overshootingTop01 = clamp(snapshot.overshootingTop01);
        storm.updraft01 = clamp(snapshot.updraft01);
        storm.coldPoolCoupling01 = clamp(snapshot.coldPoolCoupling01);
        storm.precipitationEfficiency01 = clamp(snapshot.precipitationEfficiency01);
        storm.hailSizeMm = clampRange(snapshot.hailSizeMm, 0.0D, 200.0D);
        storm.organizationCoupling01 = clamp(snapshot.organizationCoupling01);
        storm.applyEvolutionMode();
        return storm;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D) || !Double.isFinite(value)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    private static double clamp(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    private static double clampRange(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    void markInInterest() {
        offscreenSeconds = 0.0D;
    }

    void markOffscreen(double dtSeconds) {
        offscreenSeconds += dtSeconds;
    }

    double offscreenSeconds() {
        return offscreenSeconds;
    }

    /** True when the simulation is actively advancing this storm. */
    public boolean simulated() {
        return offscreenSeconds <= 0.0D && active;
    }

    /** Debug/test helper: jump to the mature part of the lifecycle without changing position. */
    void forceMature() {
        ageSeconds = lifetimeSeconds * 0.45D;
        updateAppearance();
    }

    void deactivate(long mergedIntoId) {
        this.active = false;
        this.intensity = 0.0D;
        this.radiusMeters = 0.0D;
        this.mergedIntoId = mergedIntoId;
        this.pendingSplitDecision = null;
        this.electrification = ElectrificationState.inactive();
    }

    public long id() {
        return id;
    }

    public StormMode mode() {
        return evolution.mode();
    }

    public StormProfile profile() {
        return profile;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double vxBlocksPerSecond() {
        return vxBlocksPerSecond;
    }

    public double vzBlocksPerSecond() {
        return vzBlocksPerSecond;
    }

    public double windXMps() {
        return windXMps;
    }

    public double windZMps() {
        return windZMps;
    }

    public double elongation() {
        return elongation;
    }

    public double orientationRadians() {
        return orientationRadians;
    }

    public double hailIntensity() {
        return hailIntensity;
    }

    /** Returns and clears the next pending electrified flash, or null when no flash is due. */
    public LightningFlashRequest consumeLightningFlash() {
        ElectrificationState state = electrification;
        if (state == null || !state.hasPendingFlash()) return null;
        long sequence = state.pendingFlashSequence;
        electrification = state.withPendingCleared();
        double power = clamp(0.35D + 0.65D * Math.max(state.charge01, intensity * 0.85D));
        return new LightningFlashRequest(id, sequence, state.charge01, power, state.flashRatePerSecond);
    }

    /** Compatibility helper: returns whether a pending lightning flash was consumed. */
    public boolean consumeLightningStrike() {
        return consumeLightningFlash() != null;
    }

    /** True while this storm is electrically active and may discharge during its current state. */
    public boolean isElectrified() {
        return electrification != null && electrification.electrified && active;
    }

    public double electrificationCharge01() {
        ElectrificationState state = electrification;
        return state == null ? 0.0D : state.charge01;
    }

    public double positiveCharge01() {
        ElectrificationState state = electrification;
        return state == null ? 0.0D : state.positiveCharge01;
    }

    public double negativeCharge01() {
        ElectrificationState state = electrification;
        return state == null ? 0.0D : state.negativeCharge01;
    }

    public double chargeSeparation01() {
        ElectrificationState state = electrification;
        return state == null ? 0.0D : state.separation01;
    }

    public double lightningFlashRatePerSecond() {
        ElectrificationState state = electrification;
        return state == null ? 0.0D : state.flashRatePerSecond;
    }

    public long lightningFlashSequence() {
        ElectrificationState state = electrification;
        return state == null ? 0L : state.flashSequence;
    }

    public ElectrificationState electrificationState() {
        return electrification == null ? ElectrificationState.initial() : electrification;
    }

    public double distanceTo(double x, double z) {
        double dx = x - this.x;
        double dz = z - this.z;
        if (elongation <= 1.0001D) return Math.sqrt(dx * dx + dz * dz);
        double cos = Math.cos(orientationRadians);
        double sin = Math.sin(orientationRadians);
        double along = dx * cos + dz * sin;
        // Forward is perpendicular to the line axis. Bow echoes and MCSs shift their apex along it.
        double forward = dx * sin - dz * cos;
        if (mode() == StormMode.BOW_ECHO || mode() == StormMode.MCS) {
            forward -= evolution.bowApex01() * radiusMeters * 0.35D;
        }
        return Math.sqrt((along / elongation) * (along / elongation) + forward * forward);
    }

    public double ageSeconds() {
        return ageSeconds;
    }

    public double lifetimeSeconds() {
        return lifetimeSeconds;
    }

    public double phase() {
        if (lifetimeSeconds <= 0.0D) return 1.0D;
        return clamp(ageSeconds / lifetimeSeconds);
    }

    public double remainingSeconds() {
        return Math.max(0.0D, lifetimeSeconds - ageSeconds);
    }

    public double radiusMeters() {
        return radiusMeters;
    }

    public double targetRadiusMeters() {
        return targetRadiusMeters;
    }

    public double peakIntensity() {
        return peakIntensity;
    }

    public double intensity() {
        return intensity;
    }

    public PrecipitationType precipitationType() {
        return precipitationType;
    }

    public StormEvolution evolution() {
        return evolution;
    }

    public StormKinematics kinematics() {
        return kinematics;
    }

    public StormRotation rotation() {
        return rotation;
    }

    /** Per-storm tornado genesis dwell/cooldown/spawn state. */
    public Tornadogenesis tornadogenesis() {
        return genesis;
    }

    public MoverHand moverHand() {
        return moverHand;
    }

    public int splitGeneration() {
        return splitGeneration;
    }

    public int splitsUsed() {
        return splitsUsed;
    }

    public double splitCooldownSeconds() {
        return splitCooldownSeconds;
    }

    public double precipitationRate01() {
        return clampRange(condensate.precipitationFlux() * 1.5D, 0.0D, 1.0D);
    }

    public double condensationLoading01() {
        return condensate.loading01();
    }

    public double downdraft01() {
        return condensate.downdraft01();
    }

    public double condensateAmount() {
        return condensate.condensate();
    }

    public double evaporationRate() {
        return condensate.evaporationRate();
    }

    public double organization01() {
        return evolution.organization01();
    }

    public double bowApex01() {
        return evolution.bowApex01();
    }

    public double rearInflowNotch01() {
        return evolution.rearInflowNotch01();
    }

    public double windSwathLengthMeters() {
        return evolution.windSwathLengthMeters();
    }

    public double windSwathPeakMps() {
        return evolution.windSwathPeakMps();
    }

    public double instability() {
        return instability;
    }

    void setInstability(double instability) {
        this.instability = clamp(instability);
    }

    void setInstabilityWeight(double instabilityWeight) {
        this.instabilityWeight = Math.max(0.0D, Math.min(1.0D, instabilityWeight));
    }

    public double moisture() {
        return moisture;
    }

    public LifecycleStage stage() {
        return stage;
    }

    public int mergeCount() {
        return mergeCount;
    }

    public boolean active() {
        return active;
    }

    public long mergedIntoId() {
        return mergedIntoId;
    }

    @Override
    public String toString() {
        return "Storm{id=" + id
            + ", mode="
            + mode()
            + ", stage="
            + stage
            + ", pos=("
            + round(x)
            + ","
            + round(z)
            + "), radius="
            + round(radiusMeters)
            + ", intensity="
            + round(intensity)
            + ", moisture="
            + round(moisture)
            + ", age="
            + round(ageSeconds)
            + "/"
            + round(lifetimeSeconds)
            + "}";
    }

    private static double round(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }
}
