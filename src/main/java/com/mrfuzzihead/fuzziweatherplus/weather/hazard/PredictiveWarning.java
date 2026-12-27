package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Forecast-derived probabilistic warning object, separate from observed-hazard WarningAlert; no future tornado
 * prediction.
 */
public final class PredictiveWarning {

    public final long id;
    public final long sourceStormId;
    public final HazardType type;
    public final WarningState state;
    public final double probability01;
    public final double confidence01;
    public final double centerX;
    public final double centerZ;
    public final double radiusMeters;
    public final double issuedAtSeconds;
    public final double updatedAtSeconds;
    public final double expiresAtSeconds;
    public final double leadTimeSeconds;
    public final boolean active;
    public final int transitions;
    public final String summary;

    public PredictiveWarning(long id, long sourceStormId, HazardType type, WarningState state, double probability01,
        double confidence01, double centerX, double centerZ, double radiusMeters, double issuedAtSeconds,
        double updatedAtSeconds, double expiresAtSeconds, double leadTimeSeconds, boolean active, int transitions,
        String summary) {
        this.id = id;
        this.sourceStormId = sourceStormId;
        this.type = type == null || type == HazardType.TORNADO ? HazardType.DOWNBURST_WIND : type;
        this.state = state == null ? WarningState.ISSUED : state;
        this.probability01 = ObservedHazard.clamp01(probability01);
        this.confidence01 = ObservedHazard.clamp01(confidence01);
        this.centerX = ObservedHazard.finiteOrZero(centerX);
        this.centerZ = ObservedHazard.finiteOrZero(centerZ);
        this.radiusMeters = Math.max(0.0D, Math.min(20000.0D, ObservedHazard.finiteOrZero(radiusMeters)));
        this.issuedAtSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(issuedAtSeconds));
        this.updatedAtSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(updatedAtSeconds));
        this.expiresAtSeconds = Math.max(this.issuedAtSeconds, ObservedHazard.finiteOrZero(expiresAtSeconds));
        this.leadTimeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(leadTimeSeconds));
        this.active = active;
        this.transitions = Math.max(0, transitions);
        this.summary = summary == null ? "" : summary;
    }

    public boolean isActiveAt(double nowSeconds) {
        return active && nowSeconds >= issuedAtSeconds - 1.0E-9D && nowSeconds <= expiresAtSeconds + 1.0E-9D;
    }

    public boolean coversPoint(double x, double z) {
        return Math.hypot(x - centerX, z - centerZ) <= radiusMeters + 1.0E-9D;
    }
}
