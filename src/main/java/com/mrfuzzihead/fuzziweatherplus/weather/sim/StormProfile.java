package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Lifecycle envelope. Durations are real-world seconds from the cited sources; the adapter scales them through
 * {@link SimulationConfig#secondsPerTick()}. Radius and intensity ranges are DESIGN values.
 *
 * <p>
 * Source: ordinary single cells usually last 20-30 minutes; multicells are longer-lived clusters; supercells commonly
 * last 1-4 hours (NWS Louisville). The multicell duration is an ASSUMPTION until a dedicated source is selected.
 * See {@code docs/meteorology/lifecycle.md} and {@code docs/CONFIGURATION.md}.
 * </p>
 */
public final class StormProfile {

    public static final StormProfile SINGLE_CELL = new StormProfile(
        StormMode.SINGLE_CELL,
        20.0D * 60.0D,
        30.0D * 60.0D,
        0.20D,
        0.75D,
        120.0D,
        300.0D,
        0.45D,
        0.80D);

    public static final StormProfile MULTICELL = new StormProfile(
        StormMode.MULTICELL,
        45.0D * 60.0D,
        75.0D * 60.0D,
        0.15D,
        0.80D,
        180.0D,
        320.0D,
        0.55D,
        0.85D);

    public static final StormProfile SQUALL_LINE = new StormProfile(
        StormMode.SQUALL_LINE,
        60.0D * 60.0D,
        2.0D * 60.0D * 60.0D,
        0.14D,
        0.82D,
        260.0D,
        620.0D,
        0.60D,
        0.95D);

    public static final StormProfile BOW_ECHO = new StormProfile(
        StormMode.BOW_ECHO,
        60.0D * 60.0D,
        2.0D * 60.0D * 60.0D,
        0.12D,
        0.82D,
        280.0D,
        650.0D,
        0.65D,
        0.95D);

    public static final StormProfile MCS = new StormProfile(
        StormMode.MCS,
        90.0D * 60.0D,
        3.0D * 60.0D * 60.0D,
        0.10D,
        0.80D,
        380.0D,
        900.0D,
        0.65D,
        1.00D);

    public static final StormProfile SUPERCELL = new StormProfile(
        StormMode.SUPERCELL,
        60.0D * 60.0D,
        4.0D * 60.0D * 60.0D,
        0.12D,
        0.77D,
        240.0D,
        420.0D,
        0.70D,
        1.00D);

    private final StormMode mode;
    private final double minLifetimeSeconds;
    private final double maxLifetimeSeconds;
    private final double formingEndFraction;
    private final double matureEndFraction;
    private final double minRadiusMeters;
    private final double maxRadiusMeters;
    private final double minPeakIntensity;
    private final double maxPeakIntensity;

    private StormProfile(StormMode mode, double minLifetimeSeconds, double maxLifetimeSeconds,
        double formingEndFraction, double matureEndFraction, double minRadiusMeters, double maxRadiusMeters,
        double minPeakIntensity, double maxPeakIntensity) {
        this.mode = mode;
        this.minLifetimeSeconds = minLifetimeSeconds;
        this.maxLifetimeSeconds = maxLifetimeSeconds;
        this.formingEndFraction = formingEndFraction;
        this.matureEndFraction = matureEndFraction;
        this.minRadiusMeters = minRadiusMeters;
        this.maxRadiusMeters = maxRadiusMeters;
        this.minPeakIntensity = minPeakIntensity;
        this.maxPeakIntensity = maxPeakIntensity;
    }

    public static StormProfile forMode(StormMode mode) {
        switch (mode) {
            case SINGLE_CELL:
                return SINGLE_CELL;
            case MULTICELL:
                return MULTICELL;
            case SQUALL_LINE:
                return SQUALL_LINE;
            case BOW_ECHO:
                return BOW_ECHO;
            case MCS:
                return MCS;
            case SUPERCELL:
                return SUPERCELL;
            default:
                throw new IllegalArgumentException("unknown storm mode: " + mode);
        }
    }

    /** Builds a configured ordinary single-cell profile. Values are validated by {@link SimulationConfig}. */
    public static StormProfile singleCell(double minLifetimeSeconds, double maxLifetimeSeconds,
        double formingEndFraction, double matureEndFraction, double minRadiusMeters, double maxRadiusMeters,
        double minPeakIntensity, double maxPeakIntensity) {
        return new StormProfile(
            StormMode.SINGLE_CELL,
            minLifetimeSeconds,
            maxLifetimeSeconds,
            formingEndFraction,
            matureEndFraction,
            minRadiusMeters,
            maxRadiusMeters,
            minPeakIntensity,
            maxPeakIntensity);
    }

    public StormMode mode() {
        return mode;
    }

    public double minLifetimeSeconds() {
        return minLifetimeSeconds;
    }

    public double maxLifetimeSeconds() {
        return maxLifetimeSeconds;
    }

    public double formingEndFraction() {
        return formingEndFraction;
    }

    public double matureEndFraction() {
        return matureEndFraction;
    }

    public double minRadiusMeters() {
        return minRadiusMeters;
    }

    public double maxRadiusMeters() {
        return maxRadiusMeters;
    }

    public double minPeakIntensity() {
        return minPeakIntensity;
    }

    public double maxPeakIntensity() {
        return maxPeakIntensity;
    }
}
