package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * Immutable answer produced by {@link ForecastEngine}.
 *
 * <p>
 * Bearing convention: {@code 0} degrees is north along {@code +Z}, {@code 90} is east along {@code +X}, {@code 180} is
 * south along {@code -Z} and {@code 270} is west along {@code -X}. The value is always normalized to {@code [0, 360)}.
 * </p>
 *
 * <p>
 * {@code etaSeconds} is only an arrival claim for {@link ForecastBasis#NOWCAST}. It is {@code 0} when the observer is
 * already inside the storm radius, a positive countdown otherwise, and a negative sentinel ({@code -1}) whenever the
 * engine refuses to claim an arrival time. {@code rangeBlocks} is finite in every case; unknown and paused reports use
 * the measured distance when one exists and {@code 0} when the input itself was invalid.
 * </p>
 */
public final class WeatherForecast {

    /** Sentinel used when no arrival time can honestly be claimed. */
    public static final double UNKNOWN_ETA_SECONDS = -1.0D;

    public final ForecastBasis basis;
    public final HazardLevel hazard;
    public final double bearingDegrees;
    public final double rangeBlocks;
    public final double etaSeconds;
    public final PrecipitationType precipitationType;
    public final StormMode mode;
    public final LifecycleStage stage;
    public final float confidence01;
    public final double horizonSeconds;
    public final String summary;

    public WeatherForecast(ForecastBasis basis, HazardLevel hazard, double bearingDegrees, double rangeBlocks,
        double etaSeconds, PrecipitationType precipitationType, StormMode mode, LifecycleStage stage,
        float confidence01, double horizonSeconds, String summary) {
        this.basis = basis == null ? ForecastBasis.UNKNOWN : basis;
        this.hazard = hazard == null ? HazardLevel.NONE : hazard;
        this.bearingDegrees = normalizeBearing(bearingDegrees);
        this.rangeBlocks = normalizeRange(rangeBlocks);
        this.etaSeconds = normalizeEta(etaSeconds);
        this.precipitationType = precipitationType == null ? PrecipitationType.RAIN : precipitationType;
        this.mode = mode == null ? StormMode.SINGLE_CELL : mode;
        this.stage = stage == null ? LifecycleStage.FORMING : stage;
        this.confidence01 = normalizeConfidence(confidence01);
        this.horizonSeconds = normalizeHorizon(horizonSeconds);
        this.summary = summary == null ? "" : summary;
    }

    private static double normalizeBearing(double value) {
        if (!isFinite(value)) return 0.0D;
        double normalized = value % 360.0D;
        if (normalized < 0.0D) normalized += 360.0D;
        if (normalized >= 360.0D) normalized -= 360.0D;
        return normalized;
    }

    private static double normalizeRange(double value) {
        if (!isFinite(value) || value < 0.0D) return 0.0D;
        return value;
    }

    private static double normalizeEta(double value) {
        if (!isFinite(value)) return UNKNOWN_ETA_SECONDS;
        return value;
    }

    private static float normalizeConfidence(float value) {
        if (!isFinite(value)) return 0.0F;
        if (value <= 0.0F) return 0.0F;
        if (value >= 1.0F) return 1.0F;
        return value;
    }

    private static double normalizeHorizon(double value) {
        if (!isFinite(value) || value <= 0.0D) return 0.0D;
        return value;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    @Override
    public String toString() {
        return "WeatherForecast{basis=" + basis
            + ", hazard="
            + hazard
            + ", bearing="
            + bearingDegrees
            + ", range="
            + rangeBlocks
            + ", eta="
            + etaSeconds
            + ", precipitation="
            + precipitationType
            + ", mode="
            + mode
            + ", stage="
            + stage
            + ", confidence="
            + confidence01
            + ", horizon="
            + horizonSeconds
            + ", summary='"
            + summary
            + "'}";
    }
}
