package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Bounded deterministic mesocyclone model for supercells.
 *
 * <p>
 * This is a pure state machine, not a rotating fluid solver. Environmental forcing is built from CAPE, deep shear,
 * storm-relative helicity for the storm's mover hand and low-to-mid directional turning, then relaxed through exact
 * first-order filters. A five-stage lifecycle (NASCENT, ORGANIZING, MATURE, OCCLUDING, DECAYING) with dwell and
 * hysteresis governs occlusion and cyclic re-organization. Morphology scalars are bounded proxies for the hook echo,
 * RFD notch, wall cloud, inflow/outflow and overshooting top; none of them changes precipitation sampling.
 * </p>
 */
public final class StormRotation {

    public static final double MIN_MESOCYCLONE_RADIUS_METERS = 80.0D;
    public static final double MAX_MESOCYCLONE_RADIUS_METERS = 1500.0D;
    public static final double DEFAULT_MAX_MESOCYCLONE_RADIUS_METERS = 600.0D;
    public static final double MAX_TILT_METERS = 220.0D;
    public static final double DEFAULT_SPLIT_STRENGTH_SCALE = 0.35D;
    public static final double MIN_SPLIT_STRENGTH = 0.15D;

    private static final double TAU_ROTATION_RISE_SECONDS = 180.0D;
    private static final double TAU_ROTATION_FALL_SECONDS = 120.0D;
    private static final double TAU_OCCLUSION_SECONDS = 120.0D;
    private static final double TAU_FLOW_SECONDS = 45.0D;
    private static final double TAU_MORPHOLOGY_SECONDS = 30.0D;
    private static final double TAU_OVERSHOOT_SECONDS = 20.0D;
    private static final double TAU_RADIUS_SECONDS = 45.0D;
    private static final double TAU_TILT_SECONDS = 90.0D;

    private static final double NASCENT_DWELL_SECONDS = 30.0D;
    private static final double MATURE_DWELL_SECONDS = 30.0D;
    private static final double OCCLUDING_DWELL_SECONDS = 30.0D;
    private static final double DECAYING_DWELL_SECONDS = 30.0D;
    private static final double FAVORABLE_DWELL_SECONDS = 60.0D;
    private static final double NASCENT_MIN_STRENGTH = 0.15D;
    private static final double MATURE_MIN_STRENGTH = 0.50D;
    private static final double REENTRY_STRENGTH = 0.10D;
    private static final double ORGANIZING_FORCING = 0.45D;
    private static final double CYCLIC_REORG_FORCING = 0.65D;
    private static final double MATURE_OCCLUSION_THRESHOLD = 0.70D;
    private static final double OCCLUDING_OCCLUSION_THRESHOLD = 0.85D;
    private static final double OCCLUDING_MAX_STRENGTH = 0.25D;
    private static final double OCCLUDING_MAX_INFLOW = 0.30D;
    private static final double CYCLIC_REORG_MAX_OCCLUSION = 0.20D;

    // Volatile so lock-free readers (reports, geometry, precipitation sampling) do not see stale or torn
    // state while a synchronized Storm tick mutates these fields. Final constants stay final.
    private volatile double updraftRotation01;
    private volatile double mesocycloneRadiusMeters;
    private volatile double tiltX;
    private volatile double tiltZ;
    private volatile double occlusion01;
    private volatile double rfdNotch01;
    private volatile double hookEcho01;
    private volatile double wallCloud01;
    private volatile double inflow01;
    private volatile double outflow01;
    private volatile double overshootingTop01;
    private volatile Stage stage;
    private volatile double forcing01;
    private volatile double stageSeconds;
    private volatile double favorableSeconds;
    private volatile int transitionCount;

    /** Creates a freshly spawned, dormant supercell rotation model: NASCENT with zero strength. */
    public StormRotation() {
        reset();
    }

    private StormRotation(Snapshot snapshot) {
        this.stage = snapshot.stage == null ? Stage.NASCENT : snapshot.stage;
        this.updraftRotation01 = clamp01(snapshot.updraftRotation01);
        this.mesocycloneRadiusMeters = clampRadius(snapshot.mesocycloneRadiusMeters);
        this.tiltX = clampTilt(snapshot.tiltX);
        this.tiltZ = clampTilt(snapshot.tiltZ);
        this.occlusion01 = clamp01(snapshot.occlusion01);
        this.rfdNotch01 = clamp01(snapshot.rfdNotch01);
        this.hookEcho01 = clamp01(snapshot.hookEcho01);
        this.wallCloud01 = clamp01(snapshot.wallCloud01);
        this.inflow01 = clamp01(snapshot.inflow01);
        this.outflow01 = clamp01(snapshot.outflow01);
        this.overshootingTop01 = clamp01(snapshot.overshootingTop01);
        this.forcing01 = clamp01(snapshot.forcing01);
        this.stageSeconds = Math.max(0.0D, finiteOrZero(snapshot.stageSeconds));
        this.favorableSeconds = Math.max(0.0D, finiteOrZero(snapshot.favorableSeconds));
        this.transitionCount = Math.max(0, snapshot.transitionCount);
    }

    /** Mesocyclone lifecycle stages, ordered from birth to decay. */
    public enum Stage {

        NASCENT,
        ORGANIZING,
        MATURE,
        OCCLUDING,
        DECAYING;

        public static Stage sanitizeOrdinal(int ordinal) {
            Stage[] values = values();
            if (ordinal < 0 || ordinal >= values.length) return NASCENT;
            return values[ordinal];
        }

        public static Stage fromOrdinal(int ordinal) {
            return sanitizeOrdinal(ordinal);
        }
    }

    /** Returns a fresh dormant model (NASCENT, zero strength). */
    public static StormRotation dormant() {
        return new StormRotation();
    }

    public static StormRotation fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) return new StormRotation();
        return new StormRotation(snapshot);
    }

    /**
     * Creates a split child from the parent's rotation: NASCENT, reduced occlusion and scaled morphology, with
     * strength scaled by {@code scale} but floored at {@link #MIN_SPLIT_STRENGTH}.
     */
    public static StormRotation fromSplit(StormRotation parent, double scale) {
        if (parent == null) return new StormRotation();
        double factor = Double.isFinite(scale) && scale > 0.0D ? clamp01(scale) : DEFAULT_SPLIT_STRENGTH_SCALE;
        StormRotation child = new StormRotation();
        child.stage = Stage.NASCENT;
        child.updraftRotation01 = clamp01(Math.max(MIN_SPLIT_STRENGTH, parent.updraftRotation01 * factor));
        child.mesocycloneRadiusMeters = clampRadius(parent.mesocycloneRadiusMeters);
        child.tiltX = clampTilt(parent.tiltX * factor);
        child.tiltZ = clampTilt(parent.tiltZ * factor);
        child.occlusion01 = clamp01(parent.occlusion01 * 0.25D);
        child.rfdNotch01 = clamp01(parent.rfdNotch01 * factor);
        child.hookEcho01 = clamp01(parent.hookEcho01 * factor);
        child.wallCloud01 = clamp01(parent.wallCloud01 * factor);
        child.inflow01 = clamp01(parent.inflow01 * factor);
        child.outflow01 = clamp01(parent.outflow01 * factor);
        child.overshootingTop01 = clamp01(parent.overshootingTop01 * factor);
        child.forcing01 = 0.0D;
        child.stageSeconds = 0.0D;
        child.favorableSeconds = 0.0D;
        child.transitionCount = 0;
        return child;
    }

    /** Resets to the freshly spawned dormant state. */
    public void reset() {
        updraftRotation01 = 0.0D;
        mesocycloneRadiusMeters = MIN_MESOCYCLONE_RADIUS_METERS;
        tiltX = 0.0D;
        tiltZ = 0.0D;
        occlusion01 = 0.0D;
        rfdNotch01 = 0.0D;
        hookEcho01 = 0.0D;
        wallCloud01 = 0.0D;
        inflow01 = 0.0D;
        outflow01 = 0.0D;
        overshootingTop01 = 0.0D;
        stage = Stage.NASCENT;
        forcing01 = 0.0D;
        stageSeconds = 0.0D;
        favorableSeconds = 0.0D;
        transitionCount = 0;
    }

    /** Copies all state from another model, sanitizing it into bounds (used when a merger adopts a survivor). */
    public void adopt(StormRotation other) {
        if (other == null) return;
        this.stage = other.stage == null ? Stage.NASCENT : other.stage;
        this.updraftRotation01 = clamp01(other.updraftRotation01);
        this.mesocycloneRadiusMeters = clampRadius(other.mesocycloneRadiusMeters);
        this.tiltX = clampTilt(other.tiltX);
        this.tiltZ = clampTilt(other.tiltZ);
        this.occlusion01 = clamp01(other.occlusion01);
        this.rfdNotch01 = clamp01(other.rfdNotch01);
        this.hookEcho01 = clamp01(other.hookEcho01);
        this.wallCloud01 = clamp01(other.wallCloud01);
        this.inflow01 = clamp01(other.inflow01);
        this.outflow01 = clamp01(other.outflow01);
        this.overshootingTop01 = clamp01(other.overshootingTop01);
        this.forcing01 = clamp01(other.forcing01);
        this.stageSeconds = Math.max(0.0D, finiteOrZero(other.stageSeconds));
        this.favorableSeconds = Math.max(0.0D, finiteOrZero(other.favorableSeconds));
        this.transitionCount = Math.max(0, other.transitionCount);
    }

    /** Advances the mesocyclone model in simulated seconds. Invalid timesteps or null inputs are ignored. */
    public void update(double dtSeconds, Input input) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds) || input == null) return;
        double dt = dtSeconds;

        boolean supercell = input.supercellMode;
        MoverHand hand = input.hand == null ? MoverHand.NONE : input.hand;
        StormKinematics kinematics = input.kinematics == null ? StormKinematics.legacy(WindVector.ZERO)
            : input.kinematics;

        double cape = Math.max(0.0D, finiteOrZero(input.capeJPerKg));
        double deepShear = Math.max(0.0D, finiteOrZero(input.bulkShearMps));
        double moisture = clamp01(input.moisture01);
        double coldPool = clamp01(input.coldPool01);
        double downdraft = clamp01(input.downdraft01);
        double precipitation = clamp01(input.precipitation01);
        double intensity = clamp01(input.intensity01);
        double stormRadius = Math.max(0.0D, finiteOrZero(input.stormRadiusMeters));
        LifecycleStage stormStage = input.stormStage == null ? LifecycleStage.FORMING : input.stormStage;

        double capeTerm = clamp01((cape - 600.0D) / 2400.0D);
        double shearTerm = clamp01((deepShear - 12.0D) / 23.0D);
        double srh = finiteOrZero(kinematics.srhForHand(hand));
        double srhTerm = clamp01(Math.max(srh, 0.0D) / 200.0D);
        double veerTerm = clamp01(Math.abs(finiteOrZero(kinematics.directionalShearDegrees())) / 60.0D);
        double kinematic = 0.28D * capeTerm + 0.24D * shearTerm + 0.30D * srhTerm + 0.18D * veerTerm;

        double moistTerm = smooth01(moisture, 0.25D, 0.65D);
        double coldPenalty = 1.0D - 0.55D * smooth01(coldPool, 0.40D, 0.85D);
        double loadPenalty = 1.0D - 0.25D * clamp01(downdraft);
        double vigor = 0.55D + 0.45D * clamp01(intensity);
        boolean dynamics = supercell && hand != MoverHand.NONE && kinematics.available();
        double forcing = dynamics ? clamp01(kinematic * moistTerm * coldPenalty * loadPenalty * vigor) : 0.0D;

        double drive = clamp01(
            0.50D * smooth01(coldPool, 0.45D, 0.85D) + 0.30D * smooth01(downdraft, 0.30D, 0.80D)
                + 0.20D * smooth01(precipitation, 0.40D, 0.90D));
        if (stormStage == LifecycleStage.DISSIPATING) drive = Math.max(drive, 0.85D);

        double previousForcing = forcing01;
        if (!supercell) {
            if (stage != Stage.DECAYING) {
                transition(Stage.DECAYING);
            }
            favorableSeconds = 0.0D;
        } else if (stage == Stage.DECAYING && updraftRotation01 < REENTRY_STRENGTH && previousForcing <= 0.0D) {
            transition(Stage.NASCENT);
            favorableSeconds = 0.0D;
        }

        stageSeconds = Math.max(0.0D, finiteOrZero(stageSeconds + dt));
        if (forcing >= ORGANIZING_FORCING) {
            favorableSeconds = Math.max(0.0D, finiteOrZero(favorableSeconds + dt));
        } else {
            favorableSeconds = 0.0D;
        }

        if (stage == Stage.NASCENT) {
            if (supercell && stageSeconds >= NASCENT_DWELL_SECONDS && updraftRotation01 >= NASCENT_MIN_STRENGTH) {
                transition(Stage.ORGANIZING);
            }
        } else if (stage == Stage.ORGANIZING) {
            if (updraftRotation01 >= MATURE_MIN_STRENGTH && favorableSeconds >= FAVORABLE_DWELL_SECONDS) {
                transition(Stage.MATURE);
            }
        } else if (stage == Stage.MATURE) {
            if (occlusion01 >= MATURE_OCCLUSION_THRESHOLD && stageSeconds >= MATURE_DWELL_SECONDS) {
                transition(Stage.OCCLUDING);
            }
        } else if (stage == Stage.OCCLUDING) {
            if (occlusion01 >= OCCLUDING_OCCLUSION_THRESHOLD && stageSeconds >= OCCLUDING_DWELL_SECONDS
                && (updraftRotation01 <= OCCLUDING_MAX_STRENGTH || inflow01 <= OCCLUDING_MAX_INFLOW)) {
                transition(Stage.DECAYING);
            }
        } else if (stage == Stage.DECAYING) {
            if (supercell && forcing >= CYCLIC_REORG_FORCING
                && occlusion01 <= CYCLIC_REORG_MAX_OCCLUSION
                && stageSeconds >= DECAYING_DWELL_SECONDS) {
                transition(Stage.ORGANIZING);
            }
        }

        double occlusionTarget;
        switch (stage) {
            case NASCENT:
            case ORGANIZING:
                occlusionTarget = 0.25D * smooth01(coldPool, 0.65D, 0.90D);
                break;
            case MATURE:
                occlusionTarget = drive;
                break;
            case OCCLUDING:
                occlusionTarget = 1.0D;
                break;
            case DECAYING:
            default:
                occlusionTarget = 0.0D;
                break;
        }

        double rotationTarget;
        switch (stage) {
            case NASCENT:
            case ORGANIZING:
                rotationTarget = forcing;
                break;
            case MATURE:
                rotationTarget = forcing * (1.0D - 0.35D * occlusion01);
                break;
            case OCCLUDING:
                rotationTarget = forcing * (1.0D - 0.85D * occlusion01);
                break;
            case DECAYING:
            default:
                rotationTarget = 0.0D;
                break;
        }

        if (!supercell) {
            rotationTarget = 0.0D;
            occlusionTarget = 0.0D;
        }

        double rotationTau = rotationTarget >= updraftRotation01 ? TAU_ROTATION_RISE_SECONDS
            : TAU_ROTATION_FALL_SECONDS;
        updraftRotation01 = clamp01(relax(updraftRotation01, rotationTarget, rotationTau, dt));
        occlusion01 = clamp01(relax(occlusion01, occlusionTarget, TAU_OCCLUSION_SECONDS, dt));

        boolean decayMorphology = !supercell || forcing <= 0.0D;

        double outflowTarget = decayMorphology ? 0.0D
            : clamp01(0.55D * coldPool + 0.30D * downdraft + 0.15D * precipitation);
        outflow01 = clamp01(relax(outflow01, outflowTarget, TAU_FLOW_SECONDS, dt));

        // Inflow is relaxed after outflow so it sees the updated outflow value on the same step.
        double inflowTarget = decayMorphology ? 0.0D
            : clamp01((0.30D + 0.70D * moistTerm) * (1.0D - 0.85D * occlusion01) * (1.0D - 0.50D * outflow01));
        inflow01 = clamp01(relax(inflow01, inflowTarget, TAU_FLOW_SECONDS, dt));

        double rfdTarget = decayMorphology ? 0.0D
            : clamp01((0.25D + 0.75D * occlusion01) * (0.30D + 0.70D * outflow01) * updraftRotation01);
        rfdNotch01 = clamp01(relax(rfdNotch01, rfdTarget, TAU_MORPHOLOGY_SECONDS, dt));

        double hookTarget = decayMorphology ? 0.0D
            : clamp01(
                updraftRotation01 * smooth01(precipitation, 0.20D, 0.80D)
                    * clamp01(0.35D + 0.65D * occlusion01 + 0.25D * rfdNotch01));
        hookEcho01 = clamp01(relax(hookEcho01, hookTarget, TAU_MORPHOLOGY_SECONDS, dt));

        double wallTarget = decayMorphology ? 0.0D
            : clamp01(updraftRotation01 * (0.30D + 0.70D * inflow01) * (1.0D - 0.60D * occlusion01));
        wallCloud01 = clamp01(relax(wallCloud01, wallTarget, TAU_MORPHOLOGY_SECONDS, dt));

        double overshootTarget = decayMorphology ? 0.0D
            : clamp01(updraftRotation01 * capeTerm * (0.50D + 0.50D * intensity));
        overshootingTop01 = clamp01(relax(overshootingTop01, overshootTarget, TAU_OVERSHOOT_SECONDS, dt));

        double radiusTarget = clamp(
            stormRadius * (0.28D + 0.32D * updraftRotation01),
            MIN_MESOCYCLONE_RADIUS_METERS,
            input.maxMesocycloneRadiusMeters);
        mesocycloneRadiusMeters = clampRadius(relax(mesocycloneRadiusMeters, radiusTarget, TAU_RADIUS_SECONDS, dt));

        double tiltMax = Math.min(0.55D * stormRadius, MAX_TILT_METERS);
        double tiltTargetX = 0.0D;
        double tiltTargetZ = 0.0D;
        if (!decayMorphology && tiltMax > 0.0D) {
            WindVector shearVector = kinematics.shearVector0to6();
            WindVector direction = shearVector == null ? WindVector.ZERO : shearVector.normalized();
            double tiltMagnitude = tiltMax * (0.25D + 0.75D * updraftRotation01)
                * clamp01(deepShear / 30.0D)
                * (1.0D - 0.30D * outflow01);
            tiltTargetX = clamp(direction.x * tiltMagnitude, -tiltMax, tiltMax);
            tiltTargetZ = clamp(direction.z * tiltMagnitude, -tiltMax, tiltMax);
        }
        tiltX = clamp(relax(tiltX, tiltTargetX, TAU_TILT_SECONDS, dt), -tiltMax, tiltMax);
        tiltZ = clamp(relax(tiltZ, tiltTargetZ, TAU_TILT_SECONDS, dt), -tiltMax, tiltMax);

        forcing01 = forcing;
        sanitizeState();
    }

    private void transition(Stage next) {
        if (next == null || next == stage) return;
        stage = next;
        stageSeconds = 0.0D;
        transitionCount++;
    }

    private void sanitizeState() {
        if (stage == null) stage = Stage.NASCENT;
        updraftRotation01 = clamp01(updraftRotation01);
        mesocycloneRadiusMeters = clampRadius(mesocycloneRadiusMeters);
        tiltX = clampTilt(tiltX);
        tiltZ = clampTilt(tiltZ);
        occlusion01 = clamp01(occlusion01);
        rfdNotch01 = clamp01(rfdNotch01);
        hookEcho01 = clamp01(hookEcho01);
        wallCloud01 = clamp01(wallCloud01);
        inflow01 = clamp01(inflow01);
        outflow01 = clamp01(outflow01);
        overshootingTop01 = clamp01(overshootingTop01);
        forcing01 = clamp01(forcing01);
        stageSeconds = Math.max(0.0D, finiteOrZero(stageSeconds));
        favorableSeconds = Math.max(0.0D, finiteOrZero(favorableSeconds));
        transitionCount = Math.max(0, transitionCount);
    }

    public double updraftRotation01() {
        return updraftRotation01;
    }

    /** Alias for {@link #updraftRotation01()} used by lifecycle and report wording. */
    public double strength() {
        return updraftRotation01;
    }

    public double mesocycloneRadiusMeters() {
        return mesocycloneRadiusMeters;
    }

    public double tiltX() {
        return tiltX;
    }

    public double tiltZ() {
        return tiltZ;
    }

    public double occlusion01() {
        return occlusion01;
    }

    public double rfdNotch01() {
        return rfdNotch01;
    }

    public double hookEcho01() {
        return hookEcho01;
    }

    public double wallCloud01() {
        return wallCloud01;
    }

    public double inflow01() {
        return inflow01;
    }

    public double outflow01() {
        return outflow01;
    }

    public double overshootingTop01() {
        return overshootingTop01;
    }

    public Stage stage() {
        return stage;
    }

    public double forcing01() {
        return forcing01;
    }

    public double stageSeconds() {
        return stageSeconds;
    }

    public double favorableSeconds() {
        return favorableSeconds;
    }

    public int transitionCount() {
        return transitionCount;
    }

    /** Normalized tilt magnitude relative to the maximum tilt, 0..1. */
    public double tiltLean01() {
        return clamp01(Math.hypot(tiltX, tiltZ) / MAX_TILT_METERS);
    }

    public Snapshot snapshot() {
        return new Snapshot(
            stage,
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
            forcing01,
            stageSeconds,
            favorableSeconds,
            transitionCount);
    }

    /** Smoothstep over [a, b], clamped to 0..1. Non-finite input returns 0. */
    public static double smooth01(double x, double a, double b) {
        double value = finiteOrZero(x);
        if (!(b > a)) return value >= b ? 1.0D : 0.0D;
        double t = clamp01((value - a) / (b - a));
        return t * t * (3.0D - 2.0D * t);
    }

    private static double relax(double value, double target, double tauSeconds, double dtSeconds) {
        if (!(tauSeconds > 0.0D) || !Double.isFinite(tauSeconds)) return target;
        double factor = 1.0D - Math.exp(-dtSeconds / tauSeconds);
        if (!Double.isFinite(factor)) factor = 1.0D;
        factor = clamp01(factor);
        double result = value + (target - value) * factor;
        return Double.isFinite(result) ? result : target;
    }

    private static double clamp(double value, double min, double max) {
        double safe = finiteOrZero(value);
        if (safe < min) return min;
        if (safe > max) return max;
        return safe;
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0D, 1.0D);
    }

    private static double clampRadius(double value) {
        return clamp(value, MIN_MESOCYCLONE_RADIUS_METERS, MAX_MESOCYCLONE_RADIUS_METERS);
    }

    private static double clampTilt(double value) {
        return clamp(value, -MAX_TILT_METERS, MAX_TILT_METERS);
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    /** Immutable inputs for one rotation update step. Normalized fields are clamped and non-finite values zeroed. */
    public static final class Input {

        public final boolean supercellMode;
        public final MoverHand hand;
        public final double capeJPerKg;
        public final double bulkShearMps;
        public final double moisture01;
        public final double coldPool01;
        public final double downdraft01;
        public final double precipitation01;
        public final double intensity01;
        public final double stormRadiusMeters;
        public final LifecycleStage stormStage;
        public final StormKinematics kinematics;
        public final double maxMesocycloneRadiusMeters;

        public Input(boolean supercellMode, MoverHand hand, double capeJPerKg, double bulkShearMps, double moisture01,
            double coldPool01, double downdraft01, double precipitation01, double intensity01, double stormRadiusMeters,
            LifecycleStage stormStage, StormKinematics kinematics) {
            this(
                supercellMode,
                hand,
                capeJPerKg,
                bulkShearMps,
                moisture01,
                coldPool01,
                downdraft01,
                precipitation01,
                intensity01,
                stormRadiusMeters,
                stormStage,
                kinematics,
                DEFAULT_MAX_MESOCYCLONE_RADIUS_METERS);
        }

        public Input(boolean supercellMode, MoverHand hand, double capeJPerKg, double bulkShearMps, double moisture01,
            double coldPool01, double downdraft01, double precipitation01, double intensity01, double stormRadiusMeters,
            LifecycleStage stormStage, StormKinematics kinematics, double maxMesocycloneRadiusMeters) {
            this.supercellMode = supercellMode;
            this.hand = hand == null ? MoverHand.NONE : hand;
            this.capeJPerKg = Math.max(0.0D, finiteOrZero(capeJPerKg));
            this.bulkShearMps = Math.max(0.0D, finiteOrZero(bulkShearMps));
            this.moisture01 = clamp01(moisture01);
            this.coldPool01 = clamp01(coldPool01);
            this.downdraft01 = clamp01(downdraft01);
            this.precipitation01 = clamp01(precipitation01);
            this.intensity01 = clamp01(intensity01);
            this.stormRadiusMeters = Math.max(0.0D, finiteOrZero(stormRadiusMeters));
            this.stormStage = stormStage == null ? LifecycleStage.FORMING : stormStage;
            this.kinematics = kinematics == null ? StormKinematics.legacy(WindVector.ZERO) : kinematics;
            this.maxMesocycloneRadiusMeters = Double.isFinite(maxMesocycloneRadiusMeters)
                ? clamp(maxMesocycloneRadiusMeters, MIN_MESOCYCLONE_RADIUS_METERS, MAX_MESOCYCLONE_RADIUS_METERS)
                : DEFAULT_MAX_MESOCYCLONE_RADIUS_METERS;
        }
    }

    /** Immutable portable snapshot of all mesocyclone state, sanitized into bounds. */
    public static final class Snapshot {

        public final Stage stage;
        public final double updraftRotation01;
        public final double mesocycloneRadiusMeters;
        public final double tiltX;
        public final double tiltZ;
        public final double occlusion01;
        public final double rfdNotch01;
        public final double hookEcho01;
        public final double wallCloud01;
        public final double inflow01;
        public final double outflow01;
        public final double overshootingTop01;
        public final double forcing01;
        public final double stageSeconds;
        public final double favorableSeconds;
        public final int transitionCount;

        public Snapshot(Stage stage, double updraftRotation01, double mesocycloneRadiusMeters, double tiltX,
            double tiltZ, double occlusion01, double rfdNotch01, double hookEcho01, double wallCloud01, double inflow01,
            double outflow01, double overshootingTop01, double forcing01, double stageSeconds, double favorableSeconds,
            int transitionCount) {
            this.stage = stage == null ? Stage.NASCENT : stage;
            this.updraftRotation01 = clamp01(updraftRotation01);
            this.mesocycloneRadiusMeters = clampRadius(mesocycloneRadiusMeters);
            this.tiltX = clampTilt(tiltX);
            this.tiltZ = clampTilt(tiltZ);
            this.occlusion01 = clamp01(occlusion01);
            this.rfdNotch01 = clamp01(rfdNotch01);
            this.hookEcho01 = clamp01(hookEcho01);
            this.wallCloud01 = clamp01(wallCloud01);
            this.inflow01 = clamp01(inflow01);
            this.outflow01 = clamp01(outflow01);
            this.overshootingTop01 = clamp01(overshootingTop01);
            this.forcing01 = clamp01(forcing01);
            this.stageSeconds = Math.max(0.0D, finiteOrZero(stageSeconds));
            this.favorableSeconds = Math.max(0.0D, finiteOrZero(favorableSeconds));
            this.transitionCount = Math.max(0, transitionCount);
        }

        public static Snapshot dormant() {
            return new StormRotation().snapshot();
        }

        public StormRotation restore() {
            return StormRotation.fromSnapshot(this);
        }

        public StormRotation toRotation() {
            return StormRotation.fromSnapshot(this);
        }
    }
}
