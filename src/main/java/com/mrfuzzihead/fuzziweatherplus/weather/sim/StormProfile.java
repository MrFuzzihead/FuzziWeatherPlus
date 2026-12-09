package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Lifecycle envelope. Durations are real-world seconds from the cited sources; the adapter scales them through
 * {@link SimulationConfig#secondsPerTick()}. Radius and intensity ranges are DESIGN values.
 *
 * <p>
 * Source: ordinary single cells usually last 20-30 minutes (UIUC single-cell guide). Supercells (1-4 hours,
 * NWS Louisville) are deliberately not part of prototype 1 because rotation, deviant motion and hooks are absent.
 * Radius is compressed for Minecraft playability rather than claiming a 10-15 km real cell. See
 * {@code docs/meteorology/lifecycle.md} and {@code docs/CONFIGURATION.md}.
 * </p>
 */
public final class StormProfile {

    public static final StormProfile SINGLE_CELL = singleCell(
        20.0D * 60.0D,
        30.0D * 60.0D,
        0.20D,
        0.75D,
        120.0D,
        300.0D,
        0.45D,
        0.80D);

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
        if (mode == StormMode.SINGLE_CELL) return SINGLE_CELL;
        throw new IllegalArgumentException("mode not implemented in prototype 1: " + mode);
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
