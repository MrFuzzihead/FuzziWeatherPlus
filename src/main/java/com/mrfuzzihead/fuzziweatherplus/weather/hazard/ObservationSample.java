package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Immutable observation/analysis-source sample for M6.3e assimilation. Auxiliary fields are NaN when not observed.
 * Synthetic samples are model-generated; no real observational/reanalysis/NWP data is bundled.
 */
public final class ObservationSample {

    public final long id;
    public final double timeSeconds;
    public final long stormId;
    public final double x;
    public final double z;
    public final double velocityXMps;
    public final double velocityZMps;
    public final double radiusMeters;
    public final float intensity01;
    public final double hazard01;
    public final double temperatureAnomalyC;
    public final double moistureAnomaly01;
    public final double pressureAnomalyHpa;
    public final float confidence01;
    public final boolean synthetic;
    public final String source;

    public ObservationSample(long id, double timeSeconds, long stormId, double x, double z, double velocityXMps,
        double velocityZMps, double radiusMeters, float intensity01, double hazard01, double temperatureAnomalyC,
        double moistureAnomaly01, double pressureAnomalyHpa, float confidence01, boolean synthetic, String source) {
        this.id = id;
        this.timeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(timeSeconds));
        this.stormId = stormId;
        this.x = ObservedHazard.finiteOrZero(x);
        this.z = ObservedHazard.finiteOrZero(z);
        this.velocityXMps = ObservedHazard.finiteOrZero(velocityXMps);
        this.velocityZMps = ObservedHazard.finiteOrZero(velocityZMps);
        this.radiusMeters = Math.max(0.0D, ObservedHazard.finiteOrZero(radiusMeters));
        this.intensity01 = (float) ObservedHazard.clamp01(intensity01);
        this.hazard01 = ObservedHazard.clamp01(hazard01);
        this.temperatureAnomalyC = temperatureAnomalyC;
        this.moistureAnomaly01 = moistureAnomaly01;
        this.pressureAnomalyHpa = pressureAnomalyHpa;
        this.confidence01 = (float) ObservedHazard.clamp01(confidence01);
        this.synthetic = synthetic;
        this.source = source == null ? "unknown" : source;
    }

    public static ObservationSample storm(long id, double timeSeconds, long stormId, double x, double z,
        double velocityXMps, double velocityZMps, double radiusMeters, float intensity01, float confidence01,
        boolean synthetic, String source) {
        return new ObservationSample(
            id,
            timeSeconds,
            stormId,
            x,
            z,
            velocityXMps,
            velocityZMps,
            radiusMeters,
            intensity01,
            0.0D,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            confidence01,
            synthetic,
            source);
    }

    public static ObservationSample environment(long id, double timeSeconds, double temperatureAnomalyC,
        double moistureAnomaly01, double pressureAnomalyHpa, float confidence01, boolean synthetic, String source) {
        return new ObservationSample(
            id,
            timeSeconds,
            -1L,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            0.0D,
            temperatureAnomalyC,
            moistureAnomaly01,
            pressureAnomalyHpa,
            confidence01,
            synthetic,
            source);
    }

    public boolean hasStormState() {
        return stormId >= 0L;
    }

    public boolean hasEnvironmentState() {
        return Double.isFinite(temperatureAnomalyC) || Double.isFinite(moistureAnomaly01)
            || Double.isFinite(pressureAnomalyHpa);
    }
}
