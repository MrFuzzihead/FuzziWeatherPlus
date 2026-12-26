package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;

/**
 * Deterministic storm-only uncertainty window/cones summary around a {@link WeatherForecast}. Contains no tornado
 * detection/genesis/path/ETA/EF forecast fields. When the nominal forecast cannot claim an ETA the window also keeps
 * the unavailable -1 sentinel rather than inventing one.
 */
public final class ForecastUncertainty {

    public final long stormId;
    public final boolean simulated;
    public final ForecastBasis nominalBasis;
    public final HazardLevel nominalHazard;
    public final double nominalBearingDegrees;
    public final double nominalRangeBlocks;
    public final double nominalEtaSeconds;
    public final double minBearingDegrees;
    public final double maxBearingDegrees;
    public final double minRangeBlocks;
    public final double maxRangeBlocks;
    public final double minEtaSeconds;
    public final double maxEtaSeconds;
    public final double confidence01;
    public final int memberCount;
    public final double horizonSeconds;
    public final String summary;

    ForecastUncertainty(long stormId, boolean simulated, WeatherForecast nominal, double minBearing, double maxBearing,
        double minRange, double maxRange, double minEta, double maxEta, double confidence01, int memberCount,
        String summary) {
        this.stormId = stormId;
        this.simulated = simulated;
        this.nominalBasis = nominal.basis;
        this.nominalHazard = nominal.hazard;
        this.nominalBearingDegrees = nominal.bearingDegrees;
        this.nominalRangeBlocks = nominal.rangeBlocks;
        this.nominalEtaSeconds = nominal.etaSeconds;
        this.minBearingDegrees = ObservedHazard.finiteOrZero(minBearing);
        this.maxBearingDegrees = ObservedHazard.finiteOrZero(maxBearing);
        this.minRangeBlocks = Math.max(0.0D, ObservedHazard.finiteOrZero(minRange));
        this.maxRangeBlocks = Math.max(0.0D, ObservedHazard.finiteOrZero(maxRange));
        this.minEtaSeconds = minEta;
        this.maxEtaSeconds = maxEta;
        this.confidence01 = ObservedHazard.clamp01(confidence01);
        this.memberCount = Math.max(1, memberCount);
        this.horizonSeconds = nominal.horizonSeconds;
        this.summary = summary == null ? "" : summary;
    }

    public boolean hasEtaWindow() {
        return minEtaSeconds >= 0.0D && maxEtaSeconds >= 0.0D && minEtaSeconds <= maxEtaSeconds;
    }
}
