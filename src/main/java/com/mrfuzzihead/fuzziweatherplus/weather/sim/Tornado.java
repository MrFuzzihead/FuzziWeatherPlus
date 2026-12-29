package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Bounded, deterministic tornado vortex and lifecycle state.
 *
 * <p>
 * This is a pure state machine and kinematic proxy, not a fluid solver or damage model. Lifecycle dwell timers and
 * hysteresis drive stage transitions; strength, radius, height, tilt, condensation and wind relax through exact
 * first-order filters; motion follows {@link TornadoMotion} around the parent storm with a bounded track offset.
 * All state fields are volatile so lock-free readers (rendering, diagnostics, persistence) see coherent values
 * while a synchronized simulation tick mutates the instance.
 * </p>
 *
 * <p>
 * Time is simulated seconds and distances/positions are blocks (treated as metres for radii, heights, path length
 * and track offsets). The instance only advances when given a valid positive finite step and a non-null input; an
 * offscreen parent pauses growth and marks the tornado offscreen. Once {@link #finished()} is true the tornado
 * stops changing.
 * </p>
 */
public final class Tornado {

    public static final double NASCENT_DWELL = 20.0D;
    public static final double ORGANIZING_DWELL = 30.0D;
    public static final double MATURE_DECAY_DWELL = 20.0D;
    public static final double RECOVERY_DWELL = 20.0D;
    public static final double DECAYING_ROPE_DWELL = 15.0D;
    public static final double DECAYING_MAX = 60.0D;
    public static final double ROPE_MIN = 20.0D;
    public static final double ROPE_MAX = 45.0D;
    public static final double ABORT_DWELL = 15.0D;
    public static final double PARENT_LOST_ROPE_DWELL = 20.0D;

    public static final double NASCENT_DWELL_SECONDS = NASCENT_DWELL;
    public static final double ORGANIZING_DWELL_SECONDS = ORGANIZING_DWELL;
    public static final double MATURE_DECAY_DWELL_SECONDS = MATURE_DECAY_DWELL;
    public static final double RECOVERY_DWELL_SECONDS = RECOVERY_DWELL;
    public static final double DECAYING_ROPE_DWELL_SECONDS = DECAYING_ROPE_DWELL;
    public static final double DECAYING_MAX_SECONDS = DECAYING_MAX;
    public static final double ROPE_MIN_SECONDS = ROPE_MIN;
    public static final double ROPE_MAX_SECONDS = ROPE_MAX;
    public static final double ABORT_DWELL_SECONDS = ABORT_DWELL;

    public static final double NASCENT_MIN_STRENGTH = 0.20D;
    public static final double MATURE_MIN_STRENGTH = 0.65D;
    public static final double ROPE_START_STRENGTH = 0.20D;
    public static final double ROPE_DONE_STRENGTH = 0.05D;

    public static final double TAU_STRENGTH_RISE_SECONDS = 35.0D;
    public static final double TAU_STRENGTH_FALL_SECONDS = 25.0D;
    public static final double TAU_RADIUS_SECONDS = 20.0D;
    public static final double TAU_HEIGHT_SECONDS = 25.0D;
    public static final double TAU_TILT_SECONDS = 30.0D;
    public static final double TAU_CONDENSATION_SECONDS = 15.0D;
    public static final double TAU_WIND_SECONDS = 25.0D;
    public static final double TAU_MOTION_SECONDS = 12.0D;
    public static final double TAU_PARENT_LOST_VELOCITY_SECONDS = 25.0D;

    public static final double MAX_TILT = 90.0D;
    public static final double MAX_TILT_METERS = MAX_TILT;
    public static final double MAX_HEIGHT = 160.0D;
    public static final double MAX_HEIGHT_METERS = MAX_HEIGHT;
    public static final double MIN_HEIGHT = 4.0D;
    public static final double MIN_RADIUS = 4.0D;
    public static final double MIN_RADIUS_METERS = MIN_RADIUS;
    public static final double MAX_LOCAL_DRIFT_BLOCKS_PER_SECOND = 2.0D;
    public static final double MAX_TRACK_HARD_FACTOR = 1.15D;
    public static final double ROPE_SMOOTHING_SECONDS = 30.0D;

    public static final double DEFAULT_MAX_LIFETIME_SECONDS = 1200.0D;
    public static final double DEFAULT_MAX_RADIUS_METERS = 120.0D;
    public static final double DEFAULT_MAX_SPEED_BLOCKS_PER_SECOND = 6.0D;

    private volatile long id;
    private volatile long parentStormId;
    private volatile double x;
    private volatile double z;
    private volatile double vxBlocksPerSecond;
    private volatile double vzBlocksPerSecond;
    private volatile double ageSeconds;
    private volatile TornadoStage stage;
    private volatile double stageSeconds;
    private volatile double conditionSeconds;
    private volatile double parentLostSeconds;
    private volatile double strength;
    private volatile double radiusMeters;
    private volatile double heightMeters;
    private volatile double tiltX;
    private volatile double tiltZ;
    private volatile double condensation01;
    private volatile double windMps;
    private volatile double peakWindMps;
    private volatile double forcing01;
    /** Debug-only forcing override used by manual validation helpers; NaN means use the simulated forcing. */
    private volatile double debugForcingOverride = Double.NaN;
    private volatile double pathDistanceMeters;
    private volatile double pathPhase;
    private volatile int transitionCount;
    private volatile double offscreenSeconds;
    private volatile double maxLifetimeSeconds;
    private volatile String lastReason;
    private volatile boolean finished;
    private volatile String finishReason;
    private volatile int cycleIndex = 1;
    private volatile double occlusion01;
    private volatile double vortexCoreRadiusMeters;
    private volatile double debrisCloudRadiusMeters;

    /** Creates a fresh dormant tornado at the origin. */
    public Tornado() {
        reset();
    }

    /** Creates a fresh nascent tornado for the given identity at a position with default limits. */
    public Tornado(long id, long parentStormId, double x, double z) {
        this(id, parentStormId, x, z, DEFAULT_MAX_LIFETIME_SECONDS);
    }

    /** Creates a fresh nascent tornado with an explicit maximum lifetime. */
    public Tornado(long id, long parentStormId, double x, double z, double maxLifetimeSeconds) {
        reset();
        this.id = id;
        this.parentStormId = parentStormId;
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.maxLifetimeSeconds = sanitizeLifetime(maxLifetimeSeconds);
    }

    /** Creates a fresh nascent tornado seeded with the simulation's tornado lifetime limit. */
    public Tornado(long id, long parentStormId, double x, double z, SimulationConfig config) {
        this(
            id,
            parentStormId,
            x,
            z,
            config == null ? DEFAULT_MAX_LIFETIME_SECONDS : config.tornadoMaxLifetimeSeconds());
    }

    private Tornado(Snapshot snapshot) {
        if (snapshot == null) {
            reset();
            return;
        }
        this.id = snapshot.id;
        this.parentStormId = snapshot.parentStormId;
        this.x = finiteOrZero(snapshot.x);
        this.z = finiteOrZero(snapshot.z);
        this.vxBlocksPerSecond = finiteOrZero(snapshot.vxBlocksPerSecond);
        this.vzBlocksPerSecond = finiteOrZero(snapshot.vzBlocksPerSecond);
        this.ageSeconds = Math.max(0.0D, finiteOrZero(snapshot.ageSeconds));
        this.stage = snapshot.stage == null ? TornadoStage.NASCENT : snapshot.stage;
        this.stageSeconds = Math.max(0.0D, finiteOrZero(snapshot.stageSeconds));
        this.conditionSeconds = Math.max(0.0D, finiteOrZero(snapshot.conditionSeconds));
        this.parentLostSeconds = Math.max(0.0D, finiteOrZero(snapshot.parentLostSeconds));
        this.strength = clamp01(snapshot.strength);
        this.radiusMeters = Math.max(MIN_RADIUS, finiteOrZero(snapshot.radiusMeters));
        this.heightMeters = clampHeight(snapshot.heightMeters);
        double[] tilt = clampTilt(snapshot.tiltX, snapshot.tiltZ);
        this.tiltX = tilt[0];
        this.tiltZ = tilt[1];
        this.condensation01 = clamp01(snapshot.condensation01);
        this.windMps = Math.max(0.0D, finiteOrZero(snapshot.windMps));
        this.peakWindMps = Math.max(this.windMps, finiteOrZero(snapshot.peakWindMps));
        this.forcing01 = clamp01(snapshot.forcing01);
        this.pathDistanceMeters = Math.max(0.0D, finiteOrZero(snapshot.pathDistanceMeters));
        this.pathPhase = Math.max(0.0D, finiteOrZero(snapshot.pathPhase));
        this.transitionCount = Math.max(0, snapshot.transitionCount);
        this.offscreenSeconds = Math.max(0.0D, finiteOrZero(snapshot.offscreenSeconds));
        this.maxLifetimeSeconds = sanitizeLifetime(snapshot.maxLifetimeSeconds);
        this.lastReason = snapshot.lastReason == null ? "" : snapshot.lastReason;
        this.finished = snapshot.finished;
        this.finishReason = snapshot.finishReason == null ? "" : snapshot.finishReason;
        this.debugForcingOverride = Double.isFinite(snapshot.debugForcingOverride)
            ? clamp01(snapshot.debugForcingOverride)
            : Double.NaN;
        this.cycleIndex = Math.max(1, snapshot.cycleIndex);
        this.occlusion01 = clamp01(snapshot.occlusion01);
        this.vortexCoreRadiusMeters = clamp(snapshot.vortexCoreRadiusMeters, 0.0D, 1000.0D);
        this.debrisCloudRadiusMeters = clamp(snapshot.debrisCloudRadiusMeters, 0.0D, 1000.0D);
    }

    /** Restores a tornado from a snapshot, or returns a fresh dormant tornado for null. */
    public static Tornado fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) return new Tornado();
        return new Tornado(snapshot);
    }

    /** Resets to a fresh nascent state at the origin with default lifetime. Identity is cleared. */
    public void reset() {
        id = 0L;
        parentStormId = -1L;
        x = 0.0D;
        z = 0.0D;
        vxBlocksPerSecond = 0.0D;
        vzBlocksPerSecond = 0.0D;
        ageSeconds = 0.0D;
        stage = TornadoStage.NASCENT;
        stageSeconds = 0.0D;
        conditionSeconds = 0.0D;
        parentLostSeconds = 0.0D;
        strength = 0.0D;
        radiusMeters = MIN_RADIUS;
        heightMeters = MIN_HEIGHT;
        tiltX = 0.0D;
        tiltZ = 0.0D;
        condensation01 = 0.0D;
        windMps = 0.0D;
        peakWindMps = 0.0D;
        forcing01 = 0.0D;
        debugForcingOverride = Double.NaN;
        pathDistanceMeters = 0.0D;
        pathPhase = 0.0D;
        transitionCount = 0;
        offscreenSeconds = 0.0D;
        maxLifetimeSeconds = DEFAULT_MAX_LIFETIME_SECONDS;
        lastReason = "nascent";
        finished = false;
        finishReason = "";
        cycleIndex = 1;
        occlusion01 = 0.0D;
        vortexCoreRadiusMeters = 0.0D;
        debrisCloudRadiusMeters = 0.0D;
    }

    /**
     * Advances the tornado by a positive finite simulated step. Invalid timesteps or null inputs are ignored.
     * Offscreen parents pause growth and mark the tornado offscreen.
     */
    public void update(double dtSeconds, Input input) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds) || input == null) return;
        if (finished) {
            lastReason = "finished:" + finishReason;
            return;
        }
        if (!input.parentSimulated()) {
            markOffscreen(dtSeconds);
            lastReason = "parent-offscreen";
            return;
        }

        double dt = dtSeconds;
        offscreenSeconds = 0.0D;
        if (Double.isFinite(input.maxLifetimeSeconds()) && input.maxLifetimeSeconds() > 0.0D) {
            maxLifetimeSeconds = input.maxLifetimeSeconds();
        }

        double forced = debugForcingOverride;
        double forcing = clamp01(Double.isFinite(forced) ? forced : input.forcing01());
        forcing01 = forcing;

        ageSeconds = Math.max(0.0D, finiteOrZero(ageSeconds + dt));
        if (ageSeconds >= maxLifetimeSeconds) {
            finished = true;
            finishReason = "max-lifetime";
            lastReason = "finished:max-lifetime";
            return;
        }

        boolean enabled = input.parentAvailable() && input.tornadoesEnabled()
            && input.supercellDynamicsEnabled()
            && input.parentMode() == StormMode.SUPERCELL
            && input.kinematicsAvailable();
        double maintain = clamp01(input.maintainForcingThreshold());
        double decay = clamp01(input.decayForcingThreshold());
        boolean badCondition = !enabled || forcing < decay;
        boolean favorable = enabled && forcing >= maintain;

        stageSeconds = Math.max(0.0D, finiteOrZero(stageSeconds + dt));
        String transitionReason = null;
        boolean transitioned = false;

        if (stage == TornadoStage.NASCENT || stage == TornadoStage.ORGANIZING || stage == TornadoStage.MATURE) {
            if (badCondition) {
                conditionSeconds = Math.max(0.0D, finiteOrZero(conditionSeconds + dt));
                double dwell = stage == TornadoStage.MATURE ? MATURE_DECAY_DWELL : ABORT_DWELL;
                if (conditionSeconds >= dwell) {
                    transition(TornadoStage.DECAYING);
                    transitionReason = "to-decaying";
                    transitioned = true;
                }
            } else {
                conditionSeconds = 0.0D;
                if (stage == TornadoStage.NASCENT && stageSeconds >= NASCENT_DWELL
                    && forcing >= maintain
                    && strength >= NASCENT_MIN_STRENGTH) {
                    transition(TornadoStage.ORGANIZING);
                    transitionReason = "to-organizing";
                    transitioned = true;
                } else if (stage == TornadoStage.ORGANIZING && stageSeconds >= ORGANIZING_DWELL
                    && forcing >= maintain
                    && strength >= MATURE_MIN_STRENGTH) {
                        transition(TornadoStage.MATURE);
                        transitionReason = "to-mature";
                        transitioned = true;
                    }
            }
        } else if (stage == TornadoStage.DECAYING) {
            if (favorable) {
                conditionSeconds = Math.max(0.0D, finiteOrZero(conditionSeconds + dt));
            } else {
                conditionSeconds = 0.0D;
            }
            if (!enabled) {
                parentLostSeconds = Math.max(0.0D, finiteOrZero(parentLostSeconds + dt));
            } else {
                parentLostSeconds = 0.0D;
            }

            if (parentLostSeconds >= PARENT_LOST_ROPE_DWELL) {
                transition(TornadoStage.ROPE_OUT);
                transitionReason = "to-rope-out-parent-lost";
                transitioned = true;
            } else if (stageSeconds >= DECAYING_MAX) {
                transition(TornadoStage.ROPE_OUT);
                transitionReason = "to-rope-out-max";
                transitioned = true;
            } else if (stageSeconds >= DECAYING_ROPE_DWELL && strength <= ROPE_START_STRENGTH) {
                transition(TornadoStage.ROPE_OUT);
                transitionReason = "to-rope-out";
                transitioned = true;
            } else if (favorable && conditionSeconds >= RECOVERY_DWELL) {
                transition(TornadoStage.ORGANIZING);
                transitionReason = "recovered-organizing";
                transitioned = true;
            }
        }

        double strengthTarget = stage == TornadoStage.NASCENT || stage == TornadoStage.ORGANIZING
            || stage == TornadoStage.MATURE ? forcing : 0.0D;
        double strengthTau = strengthTarget >= strength ? TAU_STRENGTH_RISE_SECONDS : TAU_STRENGTH_FALL_SECONDS;
        strength = clamp01(relax(strength, strengthTarget, strengthTau, dt));

        double rope = stage == TornadoStage.ROPE_OUT ? smoothstep(clamp01(stageSeconds / ROPE_SMOOTHING_SECONDS))
            : 0.0D;

        double meso = Math.max(0.0D, finiteOrZero(input.mesocycloneRadiusMeters()));
        double stormRadius = Math.max(0.0D, finiteOrZero(input.stormRadiusMeters()));
        double maxRadius = Math.max(MIN_RADIUS, finiteOrZero(input.maxRadiusMeters()));
        double hook = clamp01(input.hookEcho01());
        double occlusion = clamp01(input.occlusion01());
        occlusion01 = clamp01(relax(occlusion01, occlusion, TAU_CONDENSATION_SECONDS, dt));
        double rfdTerm = clamp01(input.rfdNotch01());
        double inflowTerm = clamp01(input.inflow01());
        double moistTerm = smoothRange(clamp01(input.moisture01()), 0.25D, 0.65D);

        double radiusTarget = (10.0D + 0.10D * meso) * (0.40D + 0.60D * strength) * (1.0D - 0.65D * rope);
        radiusTarget = clamp(radiusTarget, MIN_RADIUS, maxRadius);
        radiusMeters = clamp(relax(radiusMeters, radiusTarget, TAU_RADIUS_SECONDS, dt), MIN_RADIUS, maxRadius);

        double heightTarget = (12.0D + 60.0D * strength + 25.0D * inflowTerm) * (1.0D - 0.45D * rope);
        heightTarget = clamp(heightTarget, MIN_HEIGHT, MAX_HEIGHT);
        heightMeters = clamp(relax(heightMeters, heightTarget, TAU_HEIGHT_SECONDS, dt), MIN_HEIGHT, MAX_HEIGHT);

        double[] tiltDirection = tiltDirection(input);
        double parentTilt = Math.hypot(finiteOrZero(input.parentTiltX()), finiteOrZero(input.parentTiltZ()));
        double tiltMagnitudeTarget = clamp(
            0.35D * parentTilt + 12.0D + 38.0D * strength + 30.0D * rope + 10.0D * rfdTerm,
            0.0D,
            MAX_TILT);
        double targetTiltX = tiltDirection[0] * tiltMagnitudeTarget;
        double targetTiltZ = tiltDirection[1] * tiltMagnitudeTarget;
        double[] tilted = clampTilt(
            relax(tiltX, targetTiltX, TAU_TILT_SECONDS, dt),
            relax(tiltZ, targetTiltZ, TAU_TILT_SECONDS, dt));
        tiltX = tilted[0];
        tiltZ = tilted[1];

        double condensationTarget = clamp01(
            (0.25D + 0.65D * strength) * (0.55D + 0.45D * moistTerm)
                * (0.75D + 0.25D * inflowTerm)
                * (1.0D - 0.45D * rope));
        condensation01 = clamp01(relax(condensation01, condensationTarget, TAU_CONDENSATION_SECONDS, dt));
        vortexCoreRadiusMeters = clamp(
            radiusMeters * (0.50D + 0.30D * condensation01 + 0.10D * (1.0D - occlusion01)),
            0.0D,
            1000.0D);
        debrisCloudRadiusMeters = clamp(
            radiusMeters * (1.10D + 1.20D * strength * condensation01) * (0.70D + 0.30D * (1.0D - occlusion01)),
            0.0D,
            1000.0D);

        double windTarget = 20.0D + 72.0D * Math.pow(strength, 1.25D)
            * (0.72D + 0.28D * inflowTerm)
            * (0.90D + 0.10D * rfdTerm)
            * (1.0D - 0.25D * rope);
        windTarget = Math.max(0.0D, finiteOrZero(windTarget));
        windMps = Math.max(0.0D, finiteOrZero(relax(windMps, windTarget, TAU_WIND_SECONDS, dt)));
        peakWindMps = Math.max(peakWindMps, windMps);

        double maxTrackOffset = Math.max(0.0D, Math.min(0.85D * stormRadius, 1.25D * meso + 40.0D));
        double maxSpeed = Math.max(0.0D, finiteOrZero(input.maxSpeedBlocksPerSecond()));
        boolean parentAvailable = input.parentAvailable();
        double parentX = finiteOrZero(input.parentX());
        double parentZ = finiteOrZero(input.parentZ());
        MoverHand hand = input.moverHand() == null ? MoverHand.NONE : input.moverHand();
        TornadoMotion.Input motionInput = new TornadoMotion.Input(
            x,
            z,
            parentAvailable,
            parentX,
            parentZ,
            finiteOrZero(input.parentVx()),
            finiteOrZero(input.parentVz()),
            finiteOrZero(input.orientationRadians()),
            hand,
            meso,
            stormRadius,
            hook,
            occlusion,
            rfdTerm,
            inflowTerm,
            strength,
            pathPhase,
            maxSpeed,
            maxTrackOffset);
        TornadoMotion.Result motion = TornadoMotion.compute(motionInput);
        double motionTau = parentAvailable ? TAU_MOTION_SECONDS : TAU_PARENT_LOST_VELOCITY_SECONDS;
        double targetVx = parentAvailable ? motion.targetVx : 0.0D;
        double targetVz = parentAvailable ? motion.targetVz : 0.0D;
        double[] velocity = TornadoMotion.clampSpeed(
            relax(vxBlocksPerSecond, targetVx, motionTau, dt),
            relax(vzBlocksPerSecond, targetVz, motionTau, dt),
            maxSpeed);
        vxBlocksPerSecond = velocity[0];
        vzBlocksPerSecond = velocity[1];

        double previousX = x;
        double previousZ = z;
        x = finiteOrZero(x + vxBlocksPerSecond * dt);
        z = finiteOrZero(z + vzBlocksPerSecond * dt);
        if (parentAvailable) {
            double hardTrack = MAX_TRACK_HARD_FACTOR * maxTrackOffset;
            double[] clampedOffset = TornadoMotion.clampTrack(x - parentX, z - parentZ, hardTrack);
            x = finiteOrZero(parentX + clampedOffset[0]);
            z = finiteOrZero(parentZ + clampedOffset[1]);
        }
        double moved = Math.hypot(x - previousX, z - previousZ);
        if (Double.isFinite(moved) && moved > 0.0D) {
            pathDistanceMeters = Math.max(0.0D, finiteOrZero(pathDistanceMeters + moved));
        }
        double phaseStep = dt * (0.002D + 0.004D * strength) * (0.5D + 0.5D * occlusion);
        pathPhase = Math.max(0.0D, finiteOrZero(pathPhase + phaseStep));

        if (stage == TornadoStage.ROPE_OUT) {
            boolean ropeDone = (stageSeconds >= ROPE_MIN && strength <= ROPE_DONE_STRENGTH) || stageSeconds >= ROPE_MAX;
            if (ropeDone) {
                finished = true;
                finishReason = "rope-out";
                lastReason = "finished:rope-out";
                sanitizeState();
                return;
            }
        }

        if (transitioned) {
            lastReason = transitionReason;
        } else if (stage == TornadoStage.DECAYING && !enabled) {
            lastReason = "parent-unavailable";
        } else if (stage == TornadoStage.DECAYING && forcing < decay) {
            lastReason = "forcing-below-decay";
        } else {
            lastReason = stageReason(stage);
        }
        sanitizeState();
    }

    private void transition(TornadoStage next) {
        if (next == null || next == stage) return;
        stage = next;
        stageSeconds = 0.0D;
        conditionSeconds = 0.0D;
        parentLostSeconds = 0.0D;
        transitionCount++;
    }

    private static String stageReason(TornadoStage stage) {
        if (stage == null) return "nascent";
        switch (stage) {
            case NASCENT:
                return "nascent";
            case ORGANIZING:
                return "organizing";
            case MATURE:
                return "mature";
            case DECAYING:
                return "decaying";
            case ROPE_OUT:
                return "rope-out";
            default:
                return "nascent";
        }
    }

    private static double[] tiltDirection(Input input) {
        StormKinematics kinematics = input.kinematics();
        if (kinematics != null && kinematics.available()) {
            WindVector shear = kinematics.shearVector0to6();
            if (shear != null) {
                double magnitude = Math.hypot(shear.x, shear.z);
                if (magnitude > 1.0E-9D && Double.isFinite(magnitude)) {
                    return new double[] { shear.x / magnitude, shear.z / magnitude };
                }
            }
        }
        double vx = finiteOrZero(input.parentVx());
        double vz = finiteOrZero(input.parentVz());
        double speed = Math.hypot(vx, vz);
        if (speed > 1.0E-6D && Double.isFinite(speed)) {
            return new double[] { vx / speed, vz / speed };
        }
        double orientation = finiteOrZero(input.orientationRadians());
        double forwardX = Math.sin(orientation);
        double forwardZ = -Math.cos(orientation);
        double forwardLength = Math.hypot(forwardX, forwardZ);
        if (forwardLength > 1.0E-9D && Double.isFinite(forwardLength)) {
            return new double[] { forwardX / forwardLength, forwardZ / forwardLength };
        }
        return new double[] { 0.0D, -1.0D };
    }

    /** Marks the tornado offscreen for a simulated duration. Non-finite or negative durations are ignored. */
    public void markOffscreen(double dtSeconds) {
        double add = Math.max(0.0D, finiteOrZero(dtSeconds));
        offscreenSeconds = Math.max(0.0D, finiteOrZero(offscreenSeconds + add));
    }

    /** Marks the tornado offscreen for one step. */
    public void markOffscreen() {
        markOffscreen(1.0D);
    }

    /** Clears the offscreen marker when the tornado returns to interest. */
    public void markInInterest() {
        offscreenSeconds = 0.0D;
    }

    /** Immediately ends the tornado without advancing its lifecycle. */
    public void endNow() {
        endNow("ended");
    }

    /** Immediately ends the tornado with a diagnostic reason (defaults to "ended" when blank). */
    public void endNow(String reason) {
        if (finished) return;
        String safe = reason == null || reason.isEmpty() ? "ended" : reason;
        finished = true;
        finishReason = safe;
        lastReason = "finished:" + safe;
    }

    /** Sanitizes all mutable fields into their finite bounded ranges. */
    public void sanitize() {
        double[] tilt = clampTilt(tiltX, tiltZ);
        tiltX = tilt[0];
        tiltZ = tilt[1];
        sanitizeState();
    }

    private void sanitizeState() {
        x = finiteOrZero(x);
        z = finiteOrZero(z);
        vxBlocksPerSecond = finiteOrZero(vxBlocksPerSecond);
        vzBlocksPerSecond = finiteOrZero(vzBlocksPerSecond);
        ageSeconds = Math.max(0.0D, finiteOrZero(ageSeconds));
        if (stage == null) stage = TornadoStage.NASCENT;
        stageSeconds = Math.max(0.0D, finiteOrZero(stageSeconds));
        conditionSeconds = Math.max(0.0D, finiteOrZero(conditionSeconds));
        parentLostSeconds = Math.max(0.0D, finiteOrZero(parentLostSeconds));
        strength = clamp01(strength);
        radiusMeters = Math.max(MIN_RADIUS, finiteOrZero(radiusMeters));
        heightMeters = clampHeight(heightMeters);
        double[] tilt = clampTilt(tiltX, tiltZ);
        tiltX = tilt[0];
        tiltZ = tilt[1];
        condensation01 = clamp01(condensation01);
        occlusion01 = clamp01(occlusion01);
        vortexCoreRadiusMeters = Math.max(0.0D, Math.min(1000.0D, finiteOrZero(vortexCoreRadiusMeters)));
        debrisCloudRadiusMeters = Math.max(0.0D, Math.min(1000.0D, finiteOrZero(debrisCloudRadiusMeters)));
        cycleIndex = Math.max(1, cycleIndex);
        windMps = Math.max(0.0D, finiteOrZero(windMps));
        peakWindMps = Math.max(windMps, finiteOrZero(peakWindMps));
        forcing01 = clamp01(forcing01);
        pathDistanceMeters = Math.max(0.0D, finiteOrZero(pathDistanceMeters));
        pathPhase = Math.max(0.0D, finiteOrZero(pathPhase));
        transitionCount = Math.max(0, transitionCount);
        offscreenSeconds = Math.max(0.0D, finiteOrZero(offscreenSeconds));
        maxLifetimeSeconds = sanitizeLifetime(maxLifetimeSeconds);
        if (lastReason == null) lastReason = "";
        if (finishReason == null) finishReason = "";
    }

    private static double smoothstep(double normalized) {
        double t = clamp01(normalized);
        return t * t * (3.0D - 2.0D * t);
    }

    private static double smoothRange(double value, double a, double b) {
        double safe = finiteOrZero(value);
        if (!(b > a)) return safe >= b ? 1.0D : 0.0D;
        return smoothstep(clamp01((safe - a) / (b - a)));
    }

    private static double relax(double value, double target, double tauSeconds, double dtSeconds) {
        if (!(tauSeconds > 0.0D) || !Double.isFinite(tauSeconds)) return target;
        double factor = 1.0D - Math.exp(-dtSeconds / tauSeconds);
        if (!Double.isFinite(factor)) factor = 1.0D;
        factor = clamp01(factor);
        double result = value + (target - value) * factor;
        return Double.isFinite(result) ? result : target;
    }

    private static double[] clampTilt(double tx, double tz) {
        double x = finiteOrZero(tx);
        double z = finiteOrZero(tz);
        double magnitude = Math.hypot(x, z);
        if (magnitude > MAX_TILT) {
            double scale = MAX_TILT / magnitude;
            x *= scale;
            z *= scale;
        }
        return new double[] { finiteOrZero(x), finiteOrZero(z) };
    }

    private static double clampHeight(double value) {
        return clamp(value, MIN_HEIGHT, MAX_HEIGHT);
    }

    private static double sanitizeLifetime(double value) {
        double safe = finiteOrZero(value);
        return safe > 0.0D ? safe : DEFAULT_MAX_LIFETIME_SECONDS;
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

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    // ---------------------------------------------------------------------
    // Getters
    // ---------------------------------------------------------------------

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

    public double vxBlocksPerSecond() {
        return vxBlocksPerSecond;
    }

    public double vzBlocksPerSecond() {
        return vzBlocksPerSecond;
    }

    public double ageSeconds() {
        return ageSeconds;
    }

    public TornadoStage stage() {
        return stage;
    }

    public double stageSeconds() {
        return stageSeconds;
    }

    public double conditionSeconds() {
        return conditionSeconds;
    }

    public double parentLostSeconds() {
        return parentLostSeconds;
    }

    public double strength() {
        return strength;
    }

    public double radiusMeters() {
        return radiusMeters;
    }

    public double heightMeters() {
        return heightMeters;
    }

    public double tiltX() {
        return tiltX;
    }

    public int cycleIndex() {
        return cycleIndex;
    }

    public double occlusion01() {
        return occlusion01;
    }

    public double vortexCoreRadiusMeters() {
        return vortexCoreRadiusMeters;
    }

    public double debrisCloudRadiusMeters() {
        return debrisCloudRadiusMeters;
    }

    void setCycleIndex(int cycleIndex) {
        this.cycleIndex = Math.max(1, cycleIndex);
    }

    public double tiltZ() {
        return tiltZ;
    }

    public double condensation01() {
        return condensation01;
    }

    public double windMps() {
        return windMps;
    }

    public double peakWindMps() {
        return peakWindMps;
    }

    public double forcing01() {
        return forcing01;
    }

    public double pathDistanceMeters() {
        return pathDistanceMeters;
    }

    public double pathPhase() {
        return pathPhase;
    }

    public int transitionCount() {
        return transitionCount;
    }

    public double offscreenSeconds() {
        return offscreenSeconds;
    }

    public double maxLifetimeSeconds() {
        return maxLifetimeSeconds;
    }

    public String lastReason() {
        return lastReason;
    }

    /** True once the tornado has terminated by rope-out, maximum lifetime or {@link #endNow()}. */
    public boolean finished() {
        return finished;
    }

    public String finishReason() {
        return finishReason;
    }

    /** EF proxy derived from the lifetime peak wind speed. */
    public TornadoIntensity intensity() {
        return TornadoIntensity.fromPeakWindMps(peakWindMps);
    }

    /** EF proxy derived from the current wind speed. */
    public TornadoIntensity currentIntensity() {
        return TornadoIntensity.fromPeakWindMps(windMps);
    }

    /** False while paused offscreen or after the tornado has finished. */
    public boolean simulated() {
        return offscreenSeconds <= 0.0D && !finished;
    }

    /** Immutable portable snapshot of all tornado state, sanitized into bounds. */
    /** Debug/manual-validation helper: keep forcing above threshold for a spawned mature test tornado. */
    public void setDebugForcingOverride(double forcing01) {
        this.debugForcingOverride = Double.isFinite(forcing01) ? clamp01(forcing01) : Double.NaN;
    }

    public Snapshot snapshot() {
        return new Snapshot(
            id,
            parentStormId,
            x,
            z,
            vxBlocksPerSecond,
            vzBlocksPerSecond,
            ageSeconds,
            stage,
            stageSeconds,
            conditionSeconds,
            parentLostSeconds,
            strength,
            radiusMeters,
            heightMeters,
            tiltX,
            tiltZ,
            condensation01,
            windMps,
            peakWindMps,
            forcing01,
            pathDistanceMeters,
            pathPhase,
            transitionCount,
            offscreenSeconds,
            maxLifetimeSeconds,
            lastReason,
            finished,
            finishReason,
            cycleIndex,
            occlusion01,
            vortexCoreRadiusMeters,
            debrisCloudRadiusMeters,
            debugForcingOverride);
    }

    /** Immutable portable snapshot of all tornado state. */
    public static final class Snapshot {

        public final long id;
        public final long parentStormId;
        public final double x;
        public final double z;
        public final double vxBlocksPerSecond;
        public final double vzBlocksPerSecond;
        public final double ageSeconds;
        public final TornadoStage stage;
        public final double stageSeconds;
        public final double conditionSeconds;
        public final double parentLostSeconds;
        public final double strength;
        public final double radiusMeters;
        public final double heightMeters;
        public final double tiltX;
        public final double tiltZ;
        public final double condensation01;
        public final double windMps;
        public final double peakWindMps;
        public final double forcing01;
        public final double pathDistanceMeters;
        public final double pathPhase;
        public final int transitionCount;
        public final double offscreenSeconds;
        public final double maxLifetimeSeconds;
        public final String lastReason;
        public final boolean finished;
        public final String finishReason;
        public final int cycleIndex;
        public final double occlusion01;
        public final double vortexCoreRadiusMeters;
        public final double debrisCloudRadiusMeters;
        /** Test/debug forcing override; NaN means use live simulated forcing. */
        public final double debugForcingOverride;

        public Snapshot(long id, long parentStormId, double x, double z, double vxBlocksPerSecond,
            double vzBlocksPerSecond, double ageSeconds, TornadoStage stage, double stageSeconds,
            double conditionSeconds, double parentLostSeconds, double strength, double radiusMeters,
            double heightMeters, double tiltX, double tiltZ, double condensation01, double windMps, double peakWindMps,
            double forcing01, double pathDistanceMeters, double pathPhase, int transitionCount, double offscreenSeconds,
            double maxLifetimeSeconds, String lastReason, boolean finished, String finishReason) {
            this(
                id,
                parentStormId,
                x,
                z,
                vxBlocksPerSecond,
                vzBlocksPerSecond,
                ageSeconds,
                stage,
                stageSeconds,
                conditionSeconds,
                parentLostSeconds,
                strength,
                radiusMeters,
                heightMeters,
                tiltX,
                tiltZ,
                condensation01,
                windMps,
                peakWindMps,
                forcing01,
                pathDistanceMeters,
                pathPhase,
                transitionCount,
                offscreenSeconds,
                maxLifetimeSeconds,
                lastReason,
                finished,
                finishReason,
                1,
                0.0D,
                0.0D,
                0.0D);
        }

        public Snapshot(long id, long parentStormId, double x, double z, double vxBlocksPerSecond,
            double vzBlocksPerSecond, double ageSeconds, TornadoStage stage, double stageSeconds,
            double conditionSeconds, double parentLostSeconds, double strength, double radiusMeters,
            double heightMeters, double tiltX, double tiltZ, double condensation01, double windMps, double peakWindMps,
            double forcing01, double pathDistanceMeters, double pathPhase, int transitionCount, double offscreenSeconds,
            double maxLifetimeSeconds, String lastReason, boolean finished, String finishReason, int cycleIndex,
            double occlusion01, double vortexCoreRadiusMeters, double debrisCloudRadiusMeters) {
            this(
                id,
                parentStormId,
                x,
                z,
                vxBlocksPerSecond,
                vzBlocksPerSecond,
                ageSeconds,
                stage,
                stageSeconds,
                conditionSeconds,
                parentLostSeconds,
                strength,
                radiusMeters,
                heightMeters,
                tiltX,
                tiltZ,
                condensation01,
                windMps,
                peakWindMps,
                forcing01,
                pathDistanceMeters,
                pathPhase,
                transitionCount,
                offscreenSeconds,
                maxLifetimeSeconds,
                lastReason,
                finished,
                finishReason,
                cycleIndex,
                occlusion01,
                vortexCoreRadiusMeters,
                debrisCloudRadiusMeters,
                Double.NaN);
        }

        public Snapshot(long id, long parentStormId, double x, double z, double vxBlocksPerSecond,
            double vzBlocksPerSecond, double ageSeconds, TornadoStage stage, double stageSeconds,
            double conditionSeconds, double parentLostSeconds, double strength, double radiusMeters,
            double heightMeters, double tiltX, double tiltZ, double condensation01, double windMps, double peakWindMps,
            double forcing01, double pathDistanceMeters, double pathPhase, int transitionCount, double offscreenSeconds,
            double maxLifetimeSeconds, String lastReason, boolean finished, String finishReason, int cycleIndex,
            double occlusion01, double vortexCoreRadiusMeters, double debrisCloudRadiusMeters,
            double debugForcingOverride) {
            this.id = id;
            this.parentStormId = parentStormId;
            this.x = finiteOrZero(x);
            this.z = finiteOrZero(z);
            this.vxBlocksPerSecond = finiteOrZero(vxBlocksPerSecond);
            this.vzBlocksPerSecond = finiteOrZero(vzBlocksPerSecond);
            this.ageSeconds = Math.max(0.0D, finiteOrZero(ageSeconds));
            this.stage = stage == null ? TornadoStage.NASCENT : stage;
            this.stageSeconds = Math.max(0.0D, finiteOrZero(stageSeconds));
            this.conditionSeconds = Math.max(0.0D, finiteOrZero(conditionSeconds));
            this.parentLostSeconds = Math.max(0.0D, finiteOrZero(parentLostSeconds));
            this.strength = clamp01(strength);
            this.radiusMeters = Math.max(MIN_RADIUS, finiteOrZero(radiusMeters));
            this.heightMeters = clampHeight(heightMeters);
            double[] tilt = clampTilt(tiltX, tiltZ);
            this.tiltX = tilt[0];
            this.tiltZ = tilt[1];
            this.condensation01 = clamp01(condensation01);
            this.windMps = Math.max(0.0D, finiteOrZero(windMps));
            this.peakWindMps = Math.max(this.windMps, finiteOrZero(peakWindMps));
            this.forcing01 = clamp01(forcing01);
            this.pathDistanceMeters = Math.max(0.0D, finiteOrZero(pathDistanceMeters));
            this.pathPhase = Math.max(0.0D, finiteOrZero(pathPhase));
            this.transitionCount = Math.max(0, transitionCount);
            this.offscreenSeconds = Math.max(0.0D, finiteOrZero(offscreenSeconds));
            this.maxLifetimeSeconds = sanitizeLifetime(maxLifetimeSeconds);
            this.lastReason = lastReason == null ? "" : lastReason;
            this.finished = finished;
            this.finishReason = finishReason == null ? "" : finishReason;
            this.cycleIndex = Math.max(1, cycleIndex);
            this.occlusion01 = clamp01(occlusion01);
            this.vortexCoreRadiusMeters = Math.max(0.0D, Math.min(1000.0D, finiteOrZero(vortexCoreRadiusMeters)));
            this.debrisCloudRadiusMeters = Math.max(0.0D, Math.min(1000.0D, finiteOrZero(debrisCloudRadiusMeters)));
            this.debugForcingOverride = Double.isFinite(debugForcingOverride) ? clamp01(debugForcingOverride)
                : Double.NaN;
        }

        public static Snapshot fresh() {
            return new Tornado().snapshot();
        }

        public Tornado restore() {
            return Tornado.fromSnapshot(this);
        }

        public Tornado toTornado() {
            return Tornado.fromSnapshot(this);
        }
    }

    /**
     * Immutable sanitized inputs for one tornado update step. Built with {@link #builder()} or
     * {@link #builder(SimulationConfig)}; {@link #fromStorm(Storm, TornadoForcing.Result, SimulationConfig)}
     * fills parent state directly from a storm.
     */
    public static final class Input {

        private final boolean parentAvailable;
        private final boolean parentSimulated;
        private final StormMode parentMode;
        private final boolean kinematicsAvailable;
        private final boolean supercellDynamicsEnabled;
        private final boolean tornadoesEnabled;
        private final TornadoForcing.Result forcingResult;
        private final double forcing01;
        private final double mesocycloneRadiusMeters;
        private final double parentTiltX;
        private final double parentTiltZ;
        private final double parentX;
        private final double parentZ;
        private final double parentVx;
        private final double parentVz;
        private final double orientationRadians;
        private final MoverHand moverHand;
        private final double hookEcho01;
        private final double occlusion01;
        private final double rfdNotch01;
        private final double inflow01;
        private final double stormRadiusMeters;
        private final LifecycleStage parentStage;
        private final double moisture01;
        private final StormKinematics kinematics;
        private final double maintainForcingThreshold;
        private final double decayForcingThreshold;
        private final double maxSpeedBlocksPerSecond;
        private final double maxRadiusMeters;
        private final double maxLifetimeSeconds;

        private Input(Builder builder) {
            this.parentAvailable = builder.parentAvailable;
            this.parentSimulated = builder.parentSimulated;
            this.parentMode = builder.parentMode == null ? StormMode.SINGLE_CELL : builder.parentMode;
            this.kinematicsAvailable = builder.kinematicsAvailable;
            this.supercellDynamicsEnabled = builder.supercellDynamicsEnabled;
            this.tornadoesEnabled = builder.tornadoesEnabled;
            this.forcingResult = builder.forcingResult;
            this.forcing01 = clamp01(
                builder.forcingResult != null ? builder.forcingResult.forcing01 : builder.forcing01);
            this.mesocycloneRadiusMeters = Math.max(0.0D, finiteOrZero(builder.mesocycloneRadiusMeters));
            this.parentTiltX = finiteOrZero(builder.parentTiltX);
            this.parentTiltZ = finiteOrZero(builder.parentTiltZ);
            this.parentX = finiteOrZero(builder.parentX);
            this.parentZ = finiteOrZero(builder.parentZ);
            this.parentVx = finiteOrZero(builder.parentVx);
            this.parentVz = finiteOrZero(builder.parentVz);
            this.orientationRadians = finiteOrZero(builder.orientationRadians);
            this.moverHand = builder.moverHand == null ? MoverHand.NONE : builder.moverHand;
            this.hookEcho01 = clamp01(builder.hookEcho01);
            this.occlusion01 = clamp01(builder.occlusion01);
            this.rfdNotch01 = clamp01(builder.rfdNotch01);
            this.inflow01 = clamp01(builder.inflow01);
            this.stormRadiusMeters = Math.max(0.0D, finiteOrZero(builder.stormRadiusMeters));
            this.parentStage = builder.parentStage == null ? LifecycleStage.FORMING : builder.parentStage;
            this.moisture01 = clamp01(builder.moisture01);
            this.kinematics = builder.kinematics;
            this.maintainForcingThreshold = clamp01(builder.maintainForcingThreshold);
            this.decayForcingThreshold = clamp01(builder.decayForcingThreshold);
            this.maxSpeedBlocksPerSecond = Math.max(0.0D, finiteOrZero(builder.maxSpeedBlocksPerSecond));
            this.maxRadiusMeters = Math.max(MIN_RADIUS, finiteOrZero(builder.maxRadiusMeters));
            this.maxLifetimeSeconds = sanitizeLifetime(builder.maxLifetimeSeconds);
        }

        public static Builder builder() {
            return new Builder(SimulationConfig.defaults());
        }

        public static Builder builder(SimulationConfig config) {
            return new Builder(config);
        }

        /**
         * Builds an input from live storm state. Null storm becomes unavailable parent; null config uses defaults.
         */
        public static Input fromStorm(Storm storm, TornadoForcing.Result forcing, SimulationConfig config,
            boolean parentSimulated) {
            Builder builder = builder(config);
            if (storm == null) {
                return builder.parentAvailable(false)
                    .parentSimulated(parentSimulated)
                    .kinematicsAvailable(false)
                    .forcingResult(forcing)
                    .build();
            }
            StormRotation rotation = storm.rotation();
            StormKinematics kinematics = storm.kinematics();
            boolean kinematicsOk = kinematics != null && kinematics.available();
            builder.parentAvailable(storm.active())
                .parentSimulated(parentSimulated)
                .parentMode(storm.mode())
                .kinematicsAvailable(kinematicsOk)
                .kinematics(kinematics)
                .forcingResult(forcing)
                .mesocycloneRadiusMeters(
                    rotation == null ? StormRotation.MIN_MESOCYCLONE_RADIUS_METERS : rotation.mesocycloneRadiusMeters())
                .parentTiltX(rotation == null ? 0.0D : rotation.tiltX())
                .parentTiltZ(rotation == null ? 0.0D : rotation.tiltZ())
                .parentX(storm.x())
                .parentZ(storm.z())
                .parentVx(storm.vxBlocksPerSecond())
                .parentVz(storm.vzBlocksPerSecond())
                .orientationRadians(storm.orientationRadians())
                .moverHand(storm.moverHand())
                .hookEcho01(rotation == null ? 0.0D : rotation.hookEcho01())
                .occlusion01(rotation == null ? 0.0D : rotation.occlusion01())
                .rfdNotch01(rotation == null ? 0.0D : rotation.rfdNotch01())
                .inflow01(rotation == null ? 0.0D : rotation.inflow01())
                .stormRadiusMeters(storm.radiusMeters())
                .parentStage(storm.stage())
                .moisture01(storm.moisture());
            return builder.build();
        }

        /** Convenience overload using {@link Storm#simulated()} for the parent simulation flag. */
        public static Input fromStorm(Storm storm, TornadoForcing.Result forcing, SimulationConfig config) {
            return fromStorm(storm, forcing, config, storm != null && storm.simulated());
        }

        public boolean parentAvailable() {
            return parentAvailable;
        }

        public boolean parentSimulated() {
            return parentSimulated;
        }

        public StormMode parentMode() {
            return parentMode;
        }

        public boolean kinematicsAvailable() {
            return kinematicsAvailable;
        }

        public boolean supercellDynamicsEnabled() {
            return supercellDynamicsEnabled;
        }

        public boolean tornadoesEnabled() {
            return tornadoesEnabled;
        }

        public TornadoForcing.Result forcingResult() {
            return forcingResult;
        }

        public double forcing01() {
            return forcing01;
        }

        public double mesocycloneRadiusMeters() {
            return mesocycloneRadiusMeters;
        }

        public double parentTiltX() {
            return parentTiltX;
        }

        public double parentTiltZ() {
            return parentTiltZ;
        }

        public double parentX() {
            return parentX;
        }

        public double parentZ() {
            return parentZ;
        }

        public double parentVx() {
            return parentVx;
        }

        public double parentVz() {
            return parentVz;
        }

        public double orientationRadians() {
            return orientationRadians;
        }

        public MoverHand moverHand() {
            return moverHand;
        }

        public double hookEcho01() {
            return hookEcho01;
        }

        public double occlusion01() {
            return occlusion01;
        }

        public double rfdNotch01() {
            return rfdNotch01;
        }

        public double inflow01() {
            return inflow01;
        }

        public double stormRadiusMeters() {
            return stormRadiusMeters;
        }

        public LifecycleStage parentStage() {
            return parentStage;
        }

        public double moisture01() {
            return moisture01;
        }

        public StormKinematics kinematics() {
            return kinematics;
        }

        public double maintainForcingThreshold() {
            return maintainForcingThreshold;
        }

        public double decayForcingThreshold() {
            return decayForcingThreshold;
        }

        public double maxSpeedBlocksPerSecond() {
            return maxSpeedBlocksPerSecond;
        }

        public double maxRadiusMeters() {
            return maxRadiusMeters;
        }

        public double maxLifetimeSeconds() {
            return maxLifetimeSeconds;
        }

        /** Fluent builder seeded with safe inactive defaults or the tornado values from a config. */
        public static final class Builder {

            private boolean parentAvailable;
            private boolean parentSimulated;
            private StormMode parentMode = StormMode.SINGLE_CELL;
            private boolean kinematicsAvailable;
            private boolean supercellDynamicsEnabled;
            private boolean tornadoesEnabled = true;
            private TornadoForcing.Result forcingResult;
            private double forcing01;
            private double mesocycloneRadiusMeters;
            private double parentTiltX;
            private double parentTiltZ;
            private double parentX;
            private double parentZ;
            private double parentVx;
            private double parentVz;
            private double orientationRadians;
            private MoverHand moverHand = MoverHand.NONE;
            private double hookEcho01;
            private double occlusion01;
            private double rfdNotch01;
            private double inflow01;
            private double stormRadiusMeters;
            private LifecycleStage parentStage = LifecycleStage.FORMING;
            private double moisture01;
            private StormKinematics kinematics;
            private double maintainForcingThreshold = 0.42D;
            private double decayForcingThreshold = 0.24D;
            private double maxSpeedBlocksPerSecond = DEFAULT_MAX_SPEED_BLOCKS_PER_SECOND;
            private double maxRadiusMeters = DEFAULT_MAX_RADIUS_METERS;
            private double maxLifetimeSeconds = DEFAULT_MAX_LIFETIME_SECONDS;

            private Builder(SimulationConfig config) {
                SimulationConfig safe = config == null ? SimulationConfig.defaults() : config;
                this.supercellDynamicsEnabled = safe.supercellDynamicsEnabled();
                this.tornadoesEnabled = safe.tornadoesEnabled();
                this.maintainForcingThreshold = safe.tornadoMaintainForcingThreshold();
                this.decayForcingThreshold = safe.tornadoDecayForcingThreshold();
                this.maxSpeedBlocksPerSecond = safe.tornadoMaxSpeedBlocksPerSecond();
                this.maxRadiusMeters = safe.tornadoMaxRadiusMeters();
                this.maxLifetimeSeconds = safe.tornadoMaxLifetimeSeconds();
            }

            public Builder parentAvailable(boolean value) {
                this.parentAvailable = value;
                return this;
            }

            public Builder parentSimulated(boolean value) {
                this.parentSimulated = value;
                return this;
            }

            public Builder parentMode(StormMode value) {
                this.parentMode = value;
                return this;
            }

            public Builder kinematicsAvailable(boolean value) {
                this.kinematicsAvailable = value;
                return this;
            }

            public Builder supercellDynamicsEnabled(boolean value) {
                this.supercellDynamicsEnabled = value;
                return this;
            }

            public Builder tornadoesEnabled(boolean value) {
                this.tornadoesEnabled = value;
                return this;
            }

            public Builder forcingResult(TornadoForcing.Result value) {
                this.forcingResult = value;
                this.forcing01 = 0.0D;
                return this;
            }

            public Builder forcing01(double value) {
                this.forcingResult = null;
                this.forcing01 = value;
                return this;
            }

            public Builder mesocycloneRadiusMeters(double value) {
                this.mesocycloneRadiusMeters = value;
                return this;
            }

            public Builder parentTiltX(double value) {
                this.parentTiltX = value;
                return this;
            }

            public Builder parentTiltZ(double value) {
                this.parentTiltZ = value;
                return this;
            }

            public Builder parentX(double value) {
                this.parentX = value;
                return this;
            }

            public Builder parentZ(double value) {
                this.parentZ = value;
                return this;
            }

            public Builder parentVx(double value) {
                this.parentVx = value;
                return this;
            }

            public Builder parentVz(double value) {
                this.parentVz = value;
                return this;
            }

            public Builder orientationRadians(double value) {
                this.orientationRadians = value;
                return this;
            }

            public Builder moverHand(MoverHand value) {
                this.moverHand = value;
                return this;
            }

            public Builder hookEcho01(double value) {
                this.hookEcho01 = value;
                return this;
            }

            public Builder occlusion01(double value) {
                this.occlusion01 = value;
                return this;
            }

            public Builder rfdNotch01(double value) {
                this.rfdNotch01 = value;
                return this;
            }

            public Builder inflow01(double value) {
                this.inflow01 = value;
                return this;
            }

            public Builder stormRadiusMeters(double value) {
                this.stormRadiusMeters = value;
                return this;
            }

            public Builder parentStage(LifecycleStage value) {
                this.parentStage = value;
                return this;
            }

            public Builder moisture01(double value) {
                this.moisture01 = value;
                return this;
            }

            public Builder kinematics(StormKinematics value) {
                this.kinematics = value;
                return this;
            }

            public Builder maintainForcingThreshold(double value) {
                this.maintainForcingThreshold = value;
                return this;
            }

            public Builder decayForcingThreshold(double value) {
                this.decayForcingThreshold = value;
                return this;
            }

            public Builder maxSpeedBlocksPerSecond(double value) {
                this.maxSpeedBlocksPerSecond = value;
                return this;
            }

            public Builder maxRadiusMeters(double value) {
                this.maxRadiusMeters = value;
                return this;
            }

            public Builder maxLifetimeSeconds(double value) {
                this.maxLifetimeSeconds = value;
                return this;
            }

            public Input build() {
                return new Input(this);
            }
        }
    }
}
