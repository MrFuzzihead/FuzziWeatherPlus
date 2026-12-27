package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Pure, deterministic tornado forcing and eligibility calculation for a supercell storm.
 *
 * <p>
 * Forcing is a bounded blend of low-level mesocyclone rotation, low-level SRH and bulk shear, RFD notch, occlusion
 * window and moisture, then damped by a cold pool and boosted by downdraft and inflow terms. The terms are bounded
 * proxies for tornadogenesis ingredients rather than a vortex solver; none of them changes storm motion,
 * precipitation or geometry by itself. Eligibility gates are evaluated separately from forcing so callers can tell
 * "the environment favors a tornado" from "this storm may legally request one now".
 * </p>
 *
 * <p>
 * All inputs are sanitized into normalized 0..1 ranges or non-negative physical ranges, and all outputs are finite.
 * </p>
 */
public final class TornadoForcing {

    public static final double MIN_STORM_RADIUS_METERS = 80.0D;
    public static final double MIN_INTENSITY01 = 0.45D;

    private static final double SRH_MIN = 50.0D;
    private static final double SRH_MAX = 200.0D;
    private static final double SHEAR_MIN_MPS = 12.0D;
    private static final double SHEAR_MAX_MPS = 30.0D;
    private static final double MOISTURE_MIN = 0.35D;
    private static final double MOISTURE_MAX = 0.70D;
    private static final double MESO_MIN = 0.50D;
    private static final double MESO_MAX = 0.85D;
    private static final double RFD_MIN = 0.20D;
    private static final double RFD_MAX = 0.70D;

    private static final double OCCLUSION_WINDOW_MIN = 0.15D;
    private static final double OCCLUSION_WINDOW_PEAK = 0.55D;
    private static final double OCCLUSION_FADE_START = 0.80D;
    private static final double OCCLUSION_FADE_END = 1.0D;
    private static final double COLD_POOL_MIN = 0.45D;
    private static final double COLD_POOL_MAX = 0.90D;
    private static final double DOWNDRAFT_MIN = 0.15D;
    private static final double DOWNDRAFT_MAX = 0.65D;
    private static final double INFLOW_MIN = 0.15D;
    private static final double INFLOW_MAX = 0.65D;

    private TornadoForcing() {}

    /**
     * Computes forcing and eligibility using the live simulation configuration, including
     * {@link SimulationConfig#tornadoesEnabled()} and the configured minimum thresholds.
     */
    public static Result compute(Input input, SimulationConfig config) {
        if (config == null) {
            return compute(input, false, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        return compute(
            input,
            config.tornadoesEnabled(),
            config.tornadoMinRotation(),
            config.tornadoMinRfd(),
            config.tornadoMinSrh0to1(),
            config.tornadoMinBulkShearMps(),
            config.tornadoMinMoisture());
    }

    /** Convenience overload using {@link SimulationConfig#defaults()}. */
    public static Result compute(Input input) {
        return compute(input, SimulationConfig.defaults());
    }

    /**
     * Computes forcing and gates with explicit thresholds. This keeps the pure calculation usable by tests and
     * diagnostics without constructing a full simulation configuration.
     */
    public static Result compute(Input input, boolean tornadoesEnabled, double minRotation, double minRfd,
        double minSrh0to1, double minBulkShearMps, double minMoisture) {
        if (input == null) {
            return Result.denied("no-input");
        }

        double srhTerm = smooth01(input.srh0to1, SRH_MIN, SRH_MAX);
        double shearTerm = smooth01(input.bulkShearMps, SHEAR_MIN_MPS, SHEAR_MAX_MPS);
        double moistTerm = smooth01(input.moisture01, MOISTURE_MIN, MOISTURE_MAX);
        double mesoTerm = smooth01(input.parentRotation01, MESO_MIN, MESO_MAX);
        double rfdTerm = smooth01(input.rfdNotch01, RFD_MIN, RFD_MAX);
        double lowLevel = clamp01(0.60D * srhTerm + 0.40D * shearTerm);
        double occlusionWindow = clamp01(
            smooth01(input.occlusion01, OCCLUSION_WINDOW_MIN, OCCLUSION_WINDOW_PEAK)
                * (1.0D - 0.55D * smooth01(input.occlusion01, OCCLUSION_FADE_START, OCCLUSION_FADE_END)));
        double coldPenalty = clamp01(1.0D - 0.55D * smooth01(input.coldPool01, COLD_POOL_MIN, COLD_POOL_MAX));
        double downdraftBoost = clamp01(0.65D + 0.35D * smooth01(input.downdraft01, DOWNDRAFT_MIN, DOWNDRAFT_MAX));
        double inflowTerm = clamp01(0.45D + 0.55D * smooth01(input.inflow01, INFLOW_MIN, INFLOW_MAX));
        double weighted = 0.32D * mesoTerm + 0.24D * lowLevel
            + 0.22D * rfdTerm
            + 0.12D * occlusionWindow
            + 0.10D * moistTerm;
        double forcing01 = clamp01(weighted * coldPenalty * downdraftBoost * inflowTerm);

        boolean gatesOk = true;
        String reason = "eligible";
        if (!tornadoesEnabled) {
            gatesOk = false;
            reason = "tornadoes-disabled";
        } else if (!input.supercellDynamicsEnabled) {
            gatesOk = false;
            reason = "supercell-dynamics-disabled";
        } else if (!input.kinematicsAvailable) {
            gatesOk = false;
            reason = "kinematics-unavailable";
        } else if (input.mesocycloneStage != StormRotation.Stage.MATURE
            && input.mesocycloneStage != StormRotation.Stage.OCCLUDING) {
                gatesOk = false;
                reason = "mesocyclone-not-mature-or-occluding";
            } else if (input.stormStage != LifecycleStage.MATURE) {
                gatesOk = false;
                reason = "lifecycle-not-mature";
            } else if (!input.stormSimulated) {
                gatesOk = false;
                reason = "storm-not-simulated";
            } else if (input.hand == MoverHand.NONE) {
                gatesOk = false;
                reason = "no-hand";
            } else if (!(input.parentRotation01 >= finiteOrZero(minRotation))) {
                gatesOk = false;
                reason = "parent-rotation-too-low";
            } else if (!(input.rfdNotch01 >= finiteOrZero(minRfd))) {
                gatesOk = false;
                reason = "rfd-too-low";
            } else if (!(input.srh0to1 >= finiteOrZero(minSrh0to1))) {
                gatesOk = false;
                reason = "srh-too-low";
            } else if (!(input.bulkShearMps >= finiteOrZero(minBulkShearMps))) {
                gatesOk = false;
                reason = "bulk-shear-too-low";
            } else if (!(input.moisture01 >= finiteOrZero(minMoisture))) {
                gatesOk = false;
                reason = "moisture-too-low";
            } else if (!(input.stormRadiusMeters >= MIN_STORM_RADIUS_METERS)) {
                gatesOk = false;
                reason = "storm-radius-too-small";
            } else if (!(input.intensity01 >= MIN_INTENSITY01)) {
                gatesOk = false;
                reason = "intensity-too-low";
            }

        return new Result(
            srhTerm,
            shearTerm,
            moistTerm,
            mesoTerm,
            rfdTerm,
            lowLevel,
            occlusionWindow,
            coldPenalty,
            downdraftBoost,
            inflowTerm,
            forcing01,
            gatesOk,
            reason);
    }

    /** Smoothstep over [a, b] clamped to 0..1. Non-finite input returns 0; empty ranges act as a step. */
    public static double smooth01(double x, double a, double b) {
        double value = finiteOrZero(x);
        if (!(b > a)) return value >= b ? 1.0D : 0.0D;
        double t = clamp01((value - a) / (b - a));
        return t * t * (3.0D - 2.0D * t);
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

    /**
     * Immutable inputs for one tornado forcing step. Fields are sanitized in the constructor: normalized fields are
     * clamped to 0..1, physical fields are made finite and non-negative, and null enums become safe defaults.
     */
    public static final class Input {

        public final double parentRotation01;
        public final StormRotation.Stage mesocycloneStage;
        public final double occlusion01;
        public final double rfdNotch01;
        public final double hookEcho01;
        public final double wallCloud01;
        public final double inflow01;
        public final double outflow01;
        public final double srh0to1;
        public final double bulkShearMps;
        public final double moisture01;
        public final double coldPool01;
        public final double downdraft01;
        public final double precipitation01;
        public final double intensity01;
        public final double stormRadiusMeters;
        public final LifecycleStage stormStage;
        public final boolean stormSimulated;
        public final boolean kinematicsAvailable;
        public final MoverHand hand;
        public final boolean supercellDynamicsEnabled;

        public Input(double parentRotation01, StormRotation.Stage mesocycloneStage, double occlusion01,
            double rfdNotch01, double hookEcho01, double wallCloud01, double inflow01, double outflow01, double srh0to1,
            double bulkShearMps, double moisture01, double coldPool01, double downdraft01, double precipitation01,
            double intensity01, double stormRadiusMeters, LifecycleStage stormStage, boolean stormSimulated,
            boolean kinematicsAvailable, MoverHand hand, boolean supercellDynamicsEnabled) {
            this.parentRotation01 = clamp01(parentRotation01);
            this.mesocycloneStage = mesocycloneStage == null ? StormRotation.Stage.NASCENT : mesocycloneStage;
            this.occlusion01 = clamp01(occlusion01);
            this.rfdNotch01 = clamp01(rfdNotch01);
            this.hookEcho01 = clamp01(hookEcho01);
            this.wallCloud01 = clamp01(wallCloud01);
            this.inflow01 = clamp01(inflow01);
            this.outflow01 = clamp01(outflow01);
            this.srh0to1 = Math.max(0.0D, finiteOrZero(srh0to1));
            this.bulkShearMps = Math.max(0.0D, finiteOrZero(bulkShearMps));
            this.moisture01 = clamp01(moisture01);
            this.coldPool01 = clamp01(coldPool01);
            this.downdraft01 = clamp01(downdraft01);
            this.precipitation01 = clamp01(precipitation01);
            this.intensity01 = clamp01(intensity01);
            this.stormRadiusMeters = Math.max(0.0D, finiteOrZero(stormRadiusMeters));
            this.stormStage = stormStage == null ? LifecycleStage.FORMING : stormStage;
            this.stormSimulated = stormSimulated;
            this.kinematicsAvailable = kinematicsAvailable;
            this.hand = hand == null ? MoverHand.NONE : hand;
            this.supercellDynamicsEnabled = supercellDynamicsEnabled;
        }
    }

    /** Immutable result of one forcing and gate evaluation. All terms are finite and clamped to 0..1. */
    public static final class Result {

        public final double srhTerm;
        public final double shearTerm;
        public final double moistTerm;
        public final double mesoTerm;
        public final double rfdTerm;
        public final double lowLevel;
        public final double occlusionWindow;
        public final double coldPenalty;
        public final double downdraftBoost;
        public final double inflowTerm;
        public final double forcing01;
        public final boolean gatesOk;
        public final String reason;

        public Result(double srhTerm, double shearTerm, double moistTerm, double mesoTerm, double rfdTerm,
            double lowLevel, double occlusionWindow, double coldPenalty, double downdraftBoost, double inflowTerm,
            double forcing01, boolean gatesOk, String reason) {
            this.srhTerm = clamp01(srhTerm);
            this.shearTerm = clamp01(shearTerm);
            this.moistTerm = clamp01(moistTerm);
            this.mesoTerm = clamp01(mesoTerm);
            this.rfdTerm = clamp01(rfdTerm);
            this.lowLevel = clamp01(lowLevel);
            this.occlusionWindow = clamp01(occlusionWindow);
            this.coldPenalty = clamp01(coldPenalty);
            this.downdraftBoost = clamp01(downdraftBoost);
            this.inflowTerm = clamp01(inflowTerm);
            this.forcing01 = clamp01(forcing01);
            this.gatesOk = gatesOk;
            this.reason = reason == null ? "" : reason;
        }

        /** Returns a zero-forcing denied result with a diagnostic reason. */
        /** Returns a bounded rescaled forcing result used by opt-in subtype-dependent tornadogenesis proxies. */
        public Result scaled(double factor) {
            double safe = Double.isFinite(factor) ? Math.max(0.25D, Math.min(1.75D, factor)) : 1.0D;
            return new Result(
                srhTerm,
                shearTerm,
                moistTerm,
                mesoTerm,
                rfdTerm,
                lowLevel,
                occlusionWindow,
                coldPenalty,
                downdraftBoost,
                inflowTerm,
                forcing01 * safe,
                gatesOk,
                reason);
        }

        public static Result denied(String reason) {
            return new Result(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D, 0.65D, 0.45D, 0.0D, false, reason);
        }

        public double srhTerm() {
            return srhTerm;
        }

        public double shearTerm() {
            return shearTerm;
        }

        public double moistTerm() {
            return moistTerm;
        }

        public double mesoTerm() {
            return mesoTerm;
        }

        public double rfdTerm() {
            return rfdTerm;
        }

        public double lowLevel() {
            return lowLevel;
        }

        public double occlusionWindow() {
            return occlusionWindow;
        }

        public double coldPenalty() {
            return coldPenalty;
        }

        public double downdraftBoost() {
            return downdraftBoost;
        }

        public double inflowTerm() {
            return inflowTerm;
        }

        public double forcing01() {
            return forcing01;
        }

        public boolean gatesOk() {
            return gatesOk;
        }

        public String reason() {
            return reason;
        }

        @Override
        public String toString() {
            return "Result[forcing01=" + forcing01 + ", gatesOk=" + gatesOk + ", reason=" + reason + "]";
        }
    }
}
