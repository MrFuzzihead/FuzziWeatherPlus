package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.List;
import java.util.Locale;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;

/**
 * Deterministic bounded diagonal Ensemble-Kalman-like assimilation cycle for M6.3e. It performs a scalar covariance
 * prediction/gain update against supplied observation samples, gates innovations, controls spread/covariance bounds
 * and stores bounded analysis diagnostics. It is not a full matrix EnKF or operational data assimilation system.
 */
public final class AssimilationCycle {

    private final AssimilationConfig config;
    private double timeSeconds;
    private double covariance01;
    private double analyzedX;
    private double analyzedZ;
    private double analyzedVelocityXMps;
    private double analyzedVelocityZMps;
    private double analyzedRadiusMeters;
    private float analyzedIntensity01;
    private double analyzedTemperatureAnomalyC;
    private double analyzedMoistureAnomaly01;
    private double analyzedPressureAnomalyHpa;
    private double lastInnovationMeters;
    private double lastInnovationMps;
    private double lastEnvironmentInnovation;
    private double lastGain01;
    private boolean lastAccepted;
    private boolean lastRejected;
    private long updateCount;
    private long acceptedCount;
    private long rejectedCount;
    private double innovationAbsSumMeters;
    private long innovationSamples;
    private boolean hasAnalysis;
    private double lastObservationTime = Double.NaN;

    public AssimilationCycle(AssimilationConfig config) {
        this.config = config == null ? AssimilationConfig.defaults() : config;
        this.covariance01 = this.config.initialCovariance01;
    }

    public AssimilationConfig config() {
        return config;
    }

    public double covariance01() {
        return covariance01;
    }

    public double spread01() {
        return Math.sqrt(Math.max(0.0D, covariance01));
    }

    public long updateCount() {
        return updateCount;
    }

    public long acceptedCount() {
        return acceptedCount;
    }

    public long rejectedCount() {
        return rejectedCount;
    }

    public double meanInnovationMeters() {
        return innovationSamples > 0L ? innovationAbsSumMeters / innovationSamples : Double.NaN;
    }

    public boolean isAssimilated() {
        return hasAnalysis;
    }

    public synchronized Update update(double nowSeconds, List<StormTrack> tracks,
        List<ObservationSample> observations) {
        if (!config.enabled) {
            return Update.disabled(covariance01, timeSeconds);
        }
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        double dt = timeSeconds <= 0.0D ? 0.0D : Math.max(0.0D, now - timeSeconds);
        timeSeconds = now;
        covariance01 = clamp(
            covariance01 + config.covarianceGrowthPerSecond * dt,
            config.covarianceFloor01,
            config.covarianceCeiling01);
        lastAccepted = false;
        lastRejected = false;
        lastInnovationMeters = 0.0D;
        lastInnovationMps = 0.0D;
        lastEnvironmentInnovation = 0.0D;
        lastGain01 = 0.0D;
        ObservationSample stormObs = null;
        ObservationSample envObs = null;
        if (observations != null) {
            for (ObservationSample sample : observations) {
                if (sample == null) continue;
                if (stormObs == null && sample.hasStormState()) stormObs = sample;
                if (envObs == null && sample.hasEnvironmentState()) envObs = sample;
            }
        }
        StormTrack matchedTrack = null;
        if (stormObs != null && tracks != null) {
            for (StormTrack track : tracks) {
                if (track != null && track.id == stormObs.stormId && track.simulated) {
                    matchedTrack = track;
                    break;
                }
            }
        }
        double innovationMeters = 0.0D;
        double innovationMps = 0.0D;
        double environmentInnovation = 0.0D;
        if (stormObs != null && matchedTrack != null) {
            double dx = stormObs.x - matchedTrack.x;
            double dz = stormObs.z - matchedTrack.z;
            innovationMeters = Math.hypot(dx, dz);
            innovationMps = Math.hypot(
                stormObs.velocityXMps - matchedTrack.velocityXMps,
                stormObs.velocityZMps - matchedTrack.velocityZMps);
            if (innovationMeters > config.maxInnovationMeters || innovationMps > config.maxVelocityInnovationMps) {
                lastRejected = true;
                rejectedCount++;
                lastInnovationMeters = innovationMeters;
                lastInnovationMps = innovationMps;
                updateCount++;
                return new Update(
                    true,
                    false,
                    true,
                    timeSeconds,
                    covariance01,
                    spread01(),
                    lastGain01,
                    lastInnovationMeters,
                    lastInnovationMps,
                    lastEnvironmentInnovation,
                    analyzedX,
                    analyzedZ,
                    analyzedVelocityXMps,
                    analyzedVelocityZMps,
                    analyzedRadiusMeters,
                    analyzedIntensity01,
                    analyzedTemperatureAnomalyC,
                    analyzedMoistureAnomaly01,
                    analyzedPressureAnomalyHpa,
                    acceptedCount,
                    rejectedCount,
                    "Assimilation innovation gated/rejected (bounded).",
                    lastObservationTime);
            }
            double R = Math.max(0.05D, 1.0D - stormObs.confidence01);
            double gain = clamp(config.observationWeight * covariance01 / (covariance01 + R), 0.0D, 0.95D);
            double boundedDx = clamp(dx * gain, -config.maxInnovationMeters, config.maxInnovationMeters);
            double boundedDz = clamp(dz * gain, -config.maxInnovationMeters, config.maxInnovationMeters);
            double vGain = gain;
            double boundedVx = clamp(
                (stormObs.velocityXMps - matchedTrack.velocityXMps) * vGain,
                -config.maxVelocityInnovationMps,
                config.maxVelocityInnovationMps);
            double boundedVz = clamp(
                (stormObs.velocityZMps - matchedTrack.velocityZMps) * vGain,
                -config.maxVelocityInnovationMps,
                config.maxVelocityInnovationMps);
            analyzedX = matchedTrack.x + boundedDx;
            analyzedZ = matchedTrack.z + boundedDz;
            analyzedVelocityXMps = matchedTrack.velocityXMps + boundedVx;
            analyzedVelocityZMps = matchedTrack.velocityZMps + boundedVz;
            analyzedRadiusMeters = Math.max(
                0.0D,
                matchedTrack.radiusMeters + clamp(
                    (stormObs.radiusMeters - matchedTrack.radiusMeters) * gain,
                    -config.maxInnovationMeters,
                    config.maxInnovationMeters));
            analyzedIntensity01 = (float) clamp01(
                matchedTrack.intensity + (stormObs.intensity01 - matchedTrack.intensity) * gain);
            covariance01 = clamp((1.0D - gain) * covariance01, config.covarianceFloor01, config.covarianceCeiling01);
            lastGain01 = gain;
            lastAccepted = true;
            acceptedCount++;
            lastObservationTime = stormObs.timeSeconds;
        }
        if (envObs != null) {
            double tempTarget = Double.isFinite(envObs.temperatureAnomalyC) ? envObs.temperatureAnomalyC : 0.0D;
            double moistTarget = Double.isFinite(envObs.moistureAnomaly01) ? envObs.moistureAnomaly01 : 0.0D;
            double pressureTarget = Double.isFinite(envObs.pressureAnomalyHpa) ? envObs.pressureAnomalyHpa : 0.0D;
            double envGain = clamp(
                config.observationWeight * covariance01 / (covariance01 + Math.max(0.05D, 1.0D - envObs.confidence01)),
                0.0D,
                0.95D);
            double dTemp = clamp(
                tempTarget - analyzedTemperatureAnomalyC,
                -config.maxEnvironmentInnovation,
                config.maxEnvironmentInnovation);
            double dMoist = clamp(
                moistTarget - analyzedMoistureAnomaly01,
                -config.maxEnvironmentInnovation,
                config.maxEnvironmentInnovation);
            double dPressure = clamp(
                pressureTarget - analyzedPressureAnomalyHpa,
                -config.maxEnvironmentInnovation * 5.0D,
                config.maxEnvironmentInnovation * 5.0D);
            analyzedTemperatureAnomalyC = clamp(analyzedTemperatureAnomalyC + envGain * dTemp, -8.0D, 8.0D);
            analyzedMoistureAnomaly01 = clamp(analyzedMoistureAnomaly01 + envGain * dMoist, -1.0D, 1.0D);
            analyzedPressureAnomalyHpa = clamp(analyzedPressureAnomalyHpa + envGain * dPressure, -25.0D, 25.0D);
            environmentInnovation = Math.abs(dTemp) + Math.abs(dMoist) + Math.abs(dPressure) / 5.0D;
            lastEnvironmentInnovation = environmentInnovation;
            lastGain01 = envGain;
            covariance01 = clamp(
                (1.0D - envGain * 0.5D) * covariance01,
                config.covarianceFloor01,
                config.covarianceCeiling01);
            if (!lastAccepted) {
                lastAccepted = true;
                acceptedCount++;
            }
            lastObservationTime = envObs.timeSeconds;
        }
        updateCount++;
        innovationSamples++;
        innovationAbsSumMeters += innovationMeters;
        lastInnovationMeters = innovationMeters;
        lastInnovationMps = innovationMps;
        hasAnalysis = lastAccepted || hasAnalysis;
        String summary = String.format(
            Locale.ROOT,
            "Bounded assimilation update=%d accepted=%d rejected=%d covariance=%.3f spread=%.3f gain=%.3f innovation=%.1fm/%.2fm/s; EK-like proxy only, synthetic/external provider seam.",
            updateCount,
            acceptedCount,
            rejectedCount,
            covariance01,
            spread01(),
            lastGain01,
            lastInnovationMeters,
            lastInnovationMps);
        return new Update(
            true,
            lastAccepted,
            lastRejected,
            timeSeconds,
            covariance01,
            spread01(),
            lastGain01,
            lastInnovationMeters,
            lastInnovationMps,
            lastEnvironmentInnovation,
            analyzedX,
            analyzedZ,
            analyzedVelocityXMps,
            analyzedVelocityZMps,
            analyzedRadiusMeters,
            analyzedIntensity01,
            analyzedTemperatureAnomalyC,
            analyzedMoistureAnomaly01,
            analyzedPressureAnomalyHpa,
            acceptedCount,
            rejectedCount,
            summary,
            lastObservationTime);
    }

    public synchronized Update currentUpdate() {
        return new Update(
            config.enabled,
            lastAccepted,
            lastRejected,
            timeSeconds,
            covariance01,
            spread01(),
            lastGain01,
            lastInnovationMeters,
            lastInnovationMps,
            lastEnvironmentInnovation,
            analyzedX,
            analyzedZ,
            analyzedVelocityXMps,
            analyzedVelocityZMps,
            analyzedRadiusMeters,
            analyzedIntensity01,
            analyzedTemperatureAnomalyC,
            analyzedMoistureAnomaly01,
            analyzedPressureAnomalyHpa,
            acceptedCount,
            rejectedCount,
            config.enabled ? "Bounded assimilation diagnostics." : "Assimilation disabled.",
            lastObservationTime);
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(
            config.enabled,
            timeSeconds,
            covariance01,
            analyzedX,
            analyzedZ,
            analyzedVelocityXMps,
            analyzedVelocityZMps,
            analyzedRadiusMeters,
            analyzedIntensity01,
            analyzedTemperatureAnomalyC,
            analyzedMoistureAnomaly01,
            analyzedPressureAnomalyHpa,
            lastInnovationMeters,
            lastInnovationMps,
            lastEnvironmentInnovation,
            lastGain01,
            lastAccepted,
            lastRejected,
            updateCount,
            acceptedCount,
            rejectedCount,
            innovationAbsSumMeters,
            innovationSamples,
            hasAnalysis,
            lastObservationTime);
    }

    public synchronized void restore(Snapshot snapshot) {
        if (snapshot == null || !config.enabled) {
            timeSeconds = 0.0D;
            covariance01 = config.initialCovariance01;
            analyzedX = 0.0D;
            analyzedZ = 0.0D;
            analyzedVelocityXMps = 0.0D;
            analyzedVelocityZMps = 0.0D;
            analyzedRadiusMeters = 0.0D;
            analyzedIntensity01 = 0.0F;
            analyzedTemperatureAnomalyC = 0.0D;
            analyzedMoistureAnomaly01 = 0.0D;
            analyzedPressureAnomalyHpa = 0.0D;
            lastInnovationMeters = 0.0D;
            lastInnovationMps = 0.0D;
            lastEnvironmentInnovation = 0.0D;
            lastGain01 = 0.0D;
            lastAccepted = false;
            lastRejected = false;
            updateCount = 0L;
            acceptedCount = 0L;
            rejectedCount = 0L;
            innovationAbsSumMeters = 0.0D;
            innovationSamples = 0L;
            hasAnalysis = false;
            lastObservationTime = Double.NaN;
            return;
        }
        timeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.timeSeconds));
        covariance01 = clamp(snapshot.covariance01, config.covarianceFloor01, config.covarianceCeiling01);
        analyzedX = ObservedHazard.finiteOrZero(snapshot.analyzedX);
        analyzedZ = ObservedHazard.finiteOrZero(snapshot.analyzedZ);
        analyzedVelocityXMps = ObservedHazard.finiteOrZero(snapshot.analyzedVelocityXMps);
        analyzedVelocityZMps = ObservedHazard.finiteOrZero(snapshot.analyzedVelocityZMps);
        analyzedRadiusMeters = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.analyzedRadiusMeters));
        analyzedIntensity01 = (float) ObservedHazard.clamp01(snapshot.analyzedIntensity01);
        analyzedTemperatureAnomalyC = clamp(snapshot.analyzedTemperatureAnomalyC, -8.0D, 8.0D);
        analyzedMoistureAnomaly01 = clamp(snapshot.analyzedMoistureAnomaly01, -1.0D, 1.0D);
        analyzedPressureAnomalyHpa = clamp(snapshot.analyzedPressureAnomalyHpa, -25.0D, 25.0D);
        lastInnovationMeters = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.lastInnovationMeters));
        lastInnovationMps = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.lastInnovationMps));
        lastEnvironmentInnovation = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.lastEnvironmentInnovation));
        lastGain01 = clamp(snapshot.lastGain01, 0.0D, 1.0D);
        lastAccepted = snapshot.lastAccepted;
        lastRejected = snapshot.lastRejected;
        updateCount = Math.max(0L, snapshot.updateCount);
        acceptedCount = Math.max(0L, snapshot.acceptedCount);
        rejectedCount = Math.max(0L, snapshot.rejectedCount);
        innovationAbsSumMeters = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.innovationAbsSumMeters));
        innovationSamples = Math.max(0L, snapshot.innovationSamples);
        hasAnalysis = snapshot.hasAnalysis;
        lastObservationTime = snapshot.lastObservationTime;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0D, 1.0D);
    }

    /** Immutable analysis update diagnostics. */
    public static final class Update {

        public final boolean enabled;
        public final boolean accepted;
        public final boolean rejected;
        public final double timeSeconds;
        public final double covariance01;
        public final double spread01;
        public final double gain01;
        public final double innovationMeters;
        public final double innovationMps;
        public final double environmentInnovation;
        public final double analyzedX;
        public final double analyzedZ;
        public final double analyzedVelocityXMps;
        public final double analyzedVelocityZMps;
        public final double analyzedRadiusMeters;
        public final float analyzedIntensity01;
        public final double analyzedTemperatureAnomalyC;
        public final double analyzedMoistureAnomaly01;
        public final double analyzedPressureAnomalyHpa;
        public final long acceptedCount;
        public final long rejectedCount;
        public final String summary;
        public final double observationTimeSeconds;

        Update(boolean enabled, boolean accepted, boolean rejected, double timeSeconds, double covariance01,
            double spread01, double gain01, double innovationMeters, double innovationMps, double environmentInnovation,
            double analyzedX, double analyzedZ, double analyzedVelocityXMps, double analyzedVelocityZMps,
            double analyzedRadiusMeters, float analyzedIntensity01, double analyzedTemperatureAnomalyC,
            double analyzedMoistureAnomaly01, double analyzedPressureAnomalyHpa, long acceptedCount, long rejectedCount,
            String summary, double observationTimeSeconds) {
            this.enabled = enabled;
            this.accepted = accepted;
            this.rejected = rejected;
            this.timeSeconds = timeSeconds;
            this.covariance01 = covariance01;
            this.spread01 = spread01;
            this.gain01 = gain01;
            this.innovationMeters = innovationMeters;
            this.innovationMps = innovationMps;
            this.environmentInnovation = environmentInnovation;
            this.analyzedX = analyzedX;
            this.analyzedZ = analyzedZ;
            this.analyzedVelocityXMps = analyzedVelocityXMps;
            this.analyzedVelocityZMps = analyzedVelocityZMps;
            this.analyzedRadiusMeters = analyzedRadiusMeters;
            this.analyzedIntensity01 = analyzedIntensity01;
            this.analyzedTemperatureAnomalyC = analyzedTemperatureAnomalyC;
            this.analyzedMoistureAnomaly01 = analyzedMoistureAnomaly01;
            this.analyzedPressureAnomalyHpa = analyzedPressureAnomalyHpa;
            this.acceptedCount = acceptedCount;
            this.rejectedCount = rejectedCount;
            this.summary = summary == null ? "" : summary;
            this.observationTimeSeconds = observationTimeSeconds;
        }

        static Update disabled(double covariance01, double timeSeconds) {
            return new Update(
                false,
                false,
                false,
                timeSeconds,
                covariance01,
                Math.sqrt(Math.max(0.0D, covariance01)),
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0F,
                0.0D,
                0.0D,
                0.0D,
                0L,
                0L,
                "Assimilation disabled.",
                Double.NaN);
        }
    }

    /** Portable bounded snapshot of assimilation state. */
    public static final class Snapshot {

        public final boolean enabled;
        public final double timeSeconds;
        public final double covariance01;
        public final double analyzedX;
        public final double analyzedZ;
        public final double analyzedVelocityXMps;
        public final double analyzedVelocityZMps;
        public final double analyzedRadiusMeters;
        public final float analyzedIntensity01;
        public final double analyzedTemperatureAnomalyC;
        public final double analyzedMoistureAnomaly01;
        public final double analyzedPressureAnomalyHpa;
        public final double lastInnovationMeters;
        public final double lastInnovationMps;
        public final double lastEnvironmentInnovation;
        public final double lastGain01;
        public final boolean lastAccepted;
        public final boolean lastRejected;
        public final long updateCount;
        public final long acceptedCount;
        public final long rejectedCount;
        public final double innovationAbsSumMeters;
        public final long innovationSamples;
        public final boolean hasAnalysis;
        public final double lastObservationTime;

        public Snapshot(boolean enabled, double timeSeconds, double covariance01, double analyzedX, double analyzedZ,
            double analyzedVelocityXMps, double analyzedVelocityZMps, double analyzedRadiusMeters,
            float analyzedIntensity01, double analyzedTemperatureAnomalyC, double analyzedMoistureAnomaly01,
            double analyzedPressureAnomalyHpa, double lastInnovationMeters, double lastInnovationMps,
            double lastEnvironmentInnovation, double lastGain01, boolean lastAccepted, boolean lastRejected,
            long updateCount, long acceptedCount, long rejectedCount, double innovationAbsSumMeters,
            long innovationSamples, boolean hasAnalysis, double lastObservationTime) {
            this.enabled = enabled;
            this.timeSeconds = timeSeconds;
            this.covariance01 = covariance01;
            this.analyzedX = analyzedX;
            this.analyzedZ = analyzedZ;
            this.analyzedVelocityXMps = analyzedVelocityXMps;
            this.analyzedVelocityZMps = analyzedVelocityZMps;
            this.analyzedRadiusMeters = analyzedRadiusMeters;
            this.analyzedIntensity01 = analyzedIntensity01;
            this.analyzedTemperatureAnomalyC = analyzedTemperatureAnomalyC;
            this.analyzedMoistureAnomaly01 = analyzedMoistureAnomaly01;
            this.analyzedPressureAnomalyHpa = analyzedPressureAnomalyHpa;
            this.lastInnovationMeters = lastInnovationMeters;
            this.lastInnovationMps = lastInnovationMps;
            this.lastEnvironmentInnovation = lastEnvironmentInnovation;
            this.lastGain01 = lastGain01;
            this.lastAccepted = lastAccepted;
            this.lastRejected = lastRejected;
            this.updateCount = updateCount;
            this.acceptedCount = acceptedCount;
            this.rejectedCount = rejectedCount;
            this.innovationAbsSumMeters = innovationAbsSumMeters;
            this.innovationSamples = innovationSamples;
            this.hasAnalysis = hasAnalysis;
            this.lastObservationTime = lastObservationTime;
        }
    }
}
