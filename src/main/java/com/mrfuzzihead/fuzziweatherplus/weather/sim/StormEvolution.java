package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Deterministic environment-driven storm organization state machine. It deliberately uses normalized inputs and
 * dwell/hysteresis instead of a random roll; the detailed physical justification is in docs/meteorology and
 * docs/M4_WEATHER_AWARENESS_AND_ORGANIZED_CONVECTION.md.
 */
public final class StormEvolution {

    public static final double MIN_DWELL_SECONDS = 180.0D;
    public static final double MCS_DWELL_SECONDS = 300.0D;
    public static final double SUPERCELL_DWELL_SECONDS = 180.0D;

    // Volatile so lock-free readers (WeatherField mode()/bowApex, reports, geometry) do not see stale
    // or torn state while a synchronized Storm tick mutates these fields. Final constants stay final.
    private volatile StormMode mode;
    private volatile double dwellSeconds;
    private volatile double organization01;
    private volatile double bowApex01;
    private volatile double rearInflowNotch01;
    private volatile double windSwathLengthMeters;
    private volatile double windSwathPeakMps;
    private volatile double densityCurrentSpeedMps;
    private volatile int transitionCount;
    private volatile String lastReason = "";

    public StormEvolution(StormMode initialMode) {
        this.mode = initialMode == null ? StormMode.SINGLE_CELL : initialMode;
        updateOrganization(0.0D);
    }

    private StormEvolution(Snapshot snapshot) {
        this.mode = snapshot.mode == null ? StormMode.SINGLE_CELL : snapshot.mode;
        this.dwellSeconds = Math.max(0.0D, snapshot.dwellSeconds);
        this.organization01 = clamp01(snapshot.organization01);
        this.bowApex01 = clamp01(snapshot.bowApex01);
        this.rearInflowNotch01 = clamp01(snapshot.rearInflowNotch01);
        this.windSwathLengthMeters = Math.max(0.0D, snapshot.windSwathLengthMeters);
        this.windSwathPeakMps = Math.max(0.0D, snapshot.windSwathPeakMps);
        this.densityCurrentSpeedMps = Math.max(0.0D, snapshot.densityCurrentSpeedMps);
        this.transitionCount = Math.max(0, snapshot.transitionCount);
        this.lastReason = snapshot.lastReason == null ? "" : snapshot.lastReason;
    }

    /** Advances organization state; returns true when the storm mode changed. */
    public boolean update(double dtSeconds, EvolutionInput input) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds) || input == null) return false;
        dwellSeconds += dtSeconds;
        StormMode next = chooseNext(input);
        if (next == mode) {
            updateOrganization(input.coldPool01);
            return false;
        }
        if (dwellSeconds < requiredDwell(mode, next)) {
            updateOrganization(input.coldPool01);
            return false;
        }
        String reason = mode + "->" + next;
        mode = next;
        dwellSeconds = 0.0D;
        transitionCount++;
        lastReason = reason;
        updateOrganization(input.coldPool01);
        return true;
    }

    /**
     * Opt-in bounded M6.3c morphology coupling: enhances organization/bow/RFI from cold-pool/outflow/anvil feedback.
     */
    public void applyFidelityCoupling(double gain, double coldPool01, double outflow01, double anvil01) {
        if (!(gain > 0.0D) || !Double.isFinite(gain)) return;
        double pool = clamp01(coldPool01);
        double outflow = clamp01(outflow01);
        double anvil = clamp01(anvil01);
        double boost = clamp01(gain) * (0.35D + 0.35D * pool + 0.20D * outflow + 0.10D * anvil);
        organization01 = clamp01(organization01 + 0.12D * boost);
        if (mode == StormMode.BOW_ECHO || mode == StormMode.MCS || mode == StormMode.SQUALL_LINE) {
            bowApex01 = clamp01(bowApex01 + 0.10D * boost * (mode == StormMode.BOW_ECHO ? 1.0D : 0.6D));
            rearInflowNotch01 = clamp01(rearInflowNotch01 + 0.08D * boost * (mode == StormMode.MCS ? 1.0D : 0.5D));
            densityCurrentSpeedMps = Math.min(60.0D, densityCurrentSpeedMps + 0.20D * boost * (0.5D + 0.5D * pool));
        }
    }

    private StormMode chooseNext(EvolutionInput input) {
        boolean supercellDynamics = input.supercellDynamicsAvailable;
        if (input.stage == LifecycleStage.DISSIPATING) {
            if (mode == StormMode.SUPERCELL) {
                // Legacy profile-less SUPERCELL storms keep their mode; dynamics-enabled ones collapse to multicell.
                return supercellDynamics ? StormMode.MULTICELL : StormMode.SUPERCELL;
            }
            if (mode == StormMode.MCS) return StormMode.SQUALL_LINE;
            if (mode == StormMode.BOW_ECHO) return StormMode.SQUALL_LINE;
            if (mode == StormMode.SQUALL_LINE) return StormMode.MULTICELL;
            if (mode == StormMode.MULTICELL) return StormMode.SINGLE_CELL;
            return mode;
        }
        double cape = Math.max(0.0D, input.capeJPerKg);
        double shear = Math.max(0.0D, input.bulkShearMps);
        double moisture = clamp01(input.moisture01);
        double lift = clamp01(input.frontLift01);
        double pool = clamp01(input.coldPool01);
        double downdraft = clamp01(input.downdraft01);
        double occlusion = clamp01(input.occlusion01);
        double directionalShear = Math.abs(input.directionalShearDegrees);
        double srh0to1 = Math.max(0.0D, input.srh0to1);
        double rkw = rkwRatio(pool, shear);

        if (mode == StormMode.SUPERCELL) {
            if (!supercellDynamics) return StormMode.SUPERCELL;
            if (cape >= 900.0D && shear >= 15.0D
                && moisture >= 0.40D
                && directionalShear >= 10.0D
                && srh0to1 >= 35.0D
                && pool <= 0.75D
                && downdraft <= 0.80D
                && occlusion <= 0.85D) {
                return StormMode.SUPERCELL;
            }
            return StormMode.MULTICELL;
        }
        if (supercellDynamics && input.stage == LifecycleStage.MATURE
            && (mode == StormMode.SINGLE_CELL || mode == StormMode.MULTICELL)
            && cape >= 1200.0D
            && shear >= 20.0D
            && moisture >= 0.55D
            && directionalShear >= 15.0D
            && srh0to1 >= 60.0D
            && pool <= 0.60D
            && downdraft <= 0.65D) {
            return StormMode.SUPERCELL;
        }

        if (mode == StormMode.SINGLE_CELL && input.stage == LifecycleStage.MATURE
            && (cape >= 700.0D || shear >= 15.0D || lift >= 0.55D || pool >= 0.35D)) {
            return StormMode.MULTICELL;
        }
        if (mode == StormMode.MULTICELL && cape >= 700.0D && shear >= 22.0D && moisture >= 0.30D) {
            return StormMode.SQUALL_LINE;
        }
        if (mode == StormMode.SQUALL_LINE && pool >= 0.40D && shear >= 12.0D && rkw >= 0.45D) {
            return StormMode.BOW_ECHO;
        }
        if (mode == StormMode.BOW_ECHO && moisture >= 0.55D && pool >= 0.50D && (cape >= 900.0D || shear >= 15.0D)) {
            return StormMode.MCS;
        }
        if (mode == StormMode.SQUALL_LINE && moisture >= 0.65D && pool >= 0.60D && cape >= 900.0D) {
            return StormMode.MCS;
        }
        return mode;
    }

    private double requiredDwell(StormMode from, StormMode to) {
        if (to == StormMode.SUPERCELL) return SUPERCELL_DWELL_SECONDS;
        if (to == StormMode.MCS) return MCS_DWELL_SECONDS;
        return MIN_DWELL_SECONDS;
    }

    private void updateOrganization(double coldPool01) {
        double pool = clamp01(coldPool01);
        double base;
        switch (mode) {
            case MULTICELL:
                base = 0.42D;
                break;
            case SQUALL_LINE:
                base = 0.68D;
                break;
            case BOW_ECHO:
                base = 0.84D;
                break;
            case MCS:
                base = 0.95D;
                break;
            case SUPERCELL:
                base = 0.78D;
                break;
            case SINGLE_CELL:
            default:
                base = 0.10D;
                break;
        }
        organization01 = clamp01(base + 0.15D * pool);
        if (mode == StormMode.BOW_ECHO || mode == StormMode.MCS) {
            bowApex01 = clamp01((organization01 - 0.55D) * 1.8D);
            rearInflowNotch01 = clamp01((pool - 0.35D) * 1.4D);
        } else {
            bowApex01 = 0.0D;
            rearInflowNotch01 = 0.0D;
        }
        densityCurrentSpeedMps = (mode == StormMode.SQUALL_LINE || mode == StormMode.BOW_ECHO || mode == StormMode.MCS)
            ? Math.min(22.0D, 4.0D + pool * 16.0D)
            : Math.min(8.0D, pool * 8.0D);
    }

    public enum RkwRegime {
        UNDERCUT,
        UPRIGHT,
        BOW
    }

    /** Coarse RKW-like regimes used by tests and diagnostics; not a continuous hydrodynamic solver. */
    public static RkwRegime rkwRegime(double coldPool01, double bulkShearMps) {
        double ratio = rkwRatio(coldPool01, bulkShearMps);
        if (ratio < 0.45D) return RkwRegime.UPRIGHT;
        if (ratio > 1.35D) return RkwRegime.UNDERCUT;
        return RkwRegime.BOW;
    }

    /** Bounded RKW-like ratio: cold-pool strength relative to low-level line-normal shear. */
    public static double rkwRatio(double coldPool01, double bulkShearMps) {
        double pool = clamp01(coldPool01);
        double shear = Math.max(0.15D, Math.abs(bulkShearMps) / 20.0D);
        return pool / shear;
    }

    public void recordMotion(double dtSeconds, boolean organized) {
        if (!(dtSeconds > 0.0D) || !organized) return;
        windSwathLengthMeters += densityCurrentSpeedMps * dtSeconds;
        windSwathPeakMps = Math.max(windSwathPeakMps, densityCurrentSpeedMps);
    }

    public StormMode mode() {
        return mode;
    }

    public double dwellSeconds() {
        return dwellSeconds;
    }

    public double organization01() {
        return organization01;
    }

    public double bowApex01() {
        return bowApex01;
    }

    public double rearInflowNotch01() {
        return rearInflowNotch01;
    }

    public double windSwathLengthMeters() {
        return windSwathLengthMeters;
    }

    public double windSwathPeakMps() {
        return windSwathPeakMps;
    }

    public double densityCurrentSpeedMps() {
        return densityCurrentSpeedMps;
    }

    public int transitionCount() {
        return transitionCount;
    }

    public String lastReason() {
        return lastReason;
    }

    public Snapshot snapshot() {
        return new Snapshot(
            mode,
            dwellSeconds,
            organization01,
            bowApex01,
            rearInflowNotch01,
            windSwathLengthMeters,
            windSwathPeakMps,
            densityCurrentSpeedMps,
            transitionCount,
            lastReason);
    }

    public static StormEvolution fromSnapshot(Snapshot snapshot) {
        return new StormEvolution(snapshot == null ? new StormEvolution(StormMode.SINGLE_CELL).snapshot() : snapshot);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    public static final class EvolutionInput {

        public final double capeJPerKg;
        public final double bulkShearMps;
        public final double moisture01;
        public final double frontLift01;
        public final double coldPool01;
        public final double downdraft01;
        public final double precipitationRate01;
        public final float intensity;
        public final LifecycleStage stage;
        public final boolean supercellDynamicsAvailable;
        public final double directionalShearDegrees;
        public final double srh0to1;
        public final double srh0to3;
        public final double occlusion01;

        public EvolutionInput(double capeJPerKg, double bulkShearMps, double moisture01, double frontLift01,
            double coldPool01, double downdraft01, double precipitationRate01, float intensity, LifecycleStage stage) {
            this(
                capeJPerKg,
                bulkShearMps,
                moisture01,
                frontLift01,
                coldPool01,
                downdraft01,
                precipitationRate01,
                intensity,
                stage,
                false,
                0.0D,
                0.0D,
                0.0D,
                0.0D);
        }

        public EvolutionInput(double capeJPerKg, double bulkShearMps, double moisture01, double frontLift01,
            double coldPool01, double downdraft01, double precipitationRate01, float intensity, LifecycleStage stage,
            boolean supercellDynamicsAvailable, double directionalShearDegrees, double srh0to1, double srh0to3,
            double occlusion01) {
            this.capeJPerKg = finite(capeJPerKg);
            this.bulkShearMps = finite(bulkShearMps);
            this.moisture01 = clamp01(moisture01);
            this.frontLift01 = clamp01(frontLift01);
            this.coldPool01 = clamp01(coldPool01);
            this.downdraft01 = clamp01(downdraft01);
            this.precipitationRate01 = clamp01(precipitationRate01);
            this.intensity = (float) clamp01(intensity);
            this.stage = stage == null ? LifecycleStage.FORMING : stage;
            this.supercellDynamicsAvailable = supercellDynamicsAvailable;
            this.directionalShearDegrees = finite(directionalShearDegrees);
            this.srh0to1 = finite(srh0to1);
            this.srh0to3 = finite(srh0to3);
            this.occlusion01 = clamp01(occlusion01);
        }

        private static double finite(double value) {
            return Double.isFinite(value) ? value : 0.0D;
        }
    }

    public static final class Snapshot {

        public final StormMode mode;
        public final double dwellSeconds;
        public final double organization01;
        public final double bowApex01;
        public final double rearInflowNotch01;
        public final double windSwathLengthMeters;
        public final double windSwathPeakMps;
        public final double densityCurrentSpeedMps;
        public final int transitionCount;
        public final String lastReason;

        public Snapshot(StormMode mode, double dwellSeconds, double organization01, double bowApex01,
            double rearInflowNotch01, double windSwathLengthMeters, double windSwathPeakMps,
            double densityCurrentSpeedMps, int transitionCount, String lastReason) {
            this.mode = mode == null ? StormMode.SINGLE_CELL : mode;
            this.dwellSeconds = Math.max(0.0D, dwellSeconds);
            this.organization01 = clamp01(organization01);
            this.bowApex01 = clamp01(bowApex01);
            this.rearInflowNotch01 = clamp01(rearInflowNotch01);
            this.windSwathLengthMeters = Math.max(0.0D, windSwathLengthMeters);
            this.windSwathPeakMps = Math.max(0.0D, windSwathPeakMps);
            this.densityCurrentSpeedMps = Math.max(0.0D, densityCurrentSpeedMps);
            this.transitionCount = Math.max(0, transitionCount);
            this.lastReason = lastReason == null ? "" : lastReason;
        }
    }
}
