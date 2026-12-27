package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;

/**
 * Deterministic bounded evolving ensemble forecast proxy for M6.3e. Members are deterministic bounded perturbations
 * of storm kinematics/radius/intensity evolved to the forecast horizon; it computes spread, covariance and
 * probabilities for storm impact/severe hazard, but is not an NWP/PDE solver and never forecasts future tornado
 * genesis/path/EF/ETA.
 */
public final class EnsembleForecastModel {

    private final EnsembleForecastConfig config;
    private final long seed;
    private long generationCount;
    private EnsembleForecast lastForecast;

    public EnsembleForecastModel(EnsembleForecastConfig config) {
        this(config, 0L);
    }

    public EnsembleForecastModel(EnsembleForecastConfig config, long seed) {
        this.config = config == null ? EnsembleForecastConfig.defaults() : config;
        this.seed = seed;
    }

    public EnsembleForecastConfig config() {
        return config;
    }

    public long seed() {
        return seed;
    }

    public long generationCount() {
        return generationCount;
    }

    public synchronized EnsembleForecast lastForecast() {
        return lastForecast;
    }

    public synchronized EnsembleForecast forecast(StormTrack track, double observerX, double observerZ,
        double nowSeconds, double horizonSeconds) {
        double horizon = Double.isFinite(horizonSeconds) && horizonSeconds > 0.0D ? horizonSeconds
            : config.horizonSeconds;
        WeatherForecast nominal = ForecastEngine.forecast(track, observerX, observerZ, nowSeconds, horizon);
        if (!config.enabled || track == null || !track.simulated || nominal.basis == ForecastBasis.UNKNOWN) {
            EnsembleForecast disabled = EnsembleForecast.disabled(track, nominal, horizon, nowSeconds);
            lastForecast = disabled;
            return disabled;
        }
        int count = config.memberCount;
        double scale = config.perturbationScale01;
        double baseSpeed = Math.hypot(track.velocityXMps, track.velocityZMps);
        double dirX = baseSpeed > 1.0E-9D ? track.velocityXMps / baseSpeed : 1.0D;
        double dirZ = baseSpeed > 1.0E-9D ? track.velocityZMps / baseSpeed : 0.0D;
        double perpX = -dirZ;
        double perpZ = dirX;
        List<EnsembleForecast.Member> members = new ArrayList<EnsembleForecast.Member>(count);
        double sumX = 0.0D;
        double sumZ = 0.0D;
        double sumVx = 0.0D;
        double sumVz = 0.0D;
        double sumEta = 0.0D;
        double sumEtaSq = 0.0D;
        double sumRange = 0.0D;
        double sumSeverity = 0.0D;
        double maxSeverity = 0.0D;
        double sumConfidence = 0.0D;
        double etaMin = Double.POSITIVE_INFINITY;
        double etaMax = Double.NEGATIVE_INFINITY;
        int etaCount = 0;
        int arrivalCount = 0;
        int hazardCount = 0;
        int impactCount = 0;
        int severeCount = 0;
        for (int m = 0; m < count; m++) {
            double uAngle = unitHash(seed, track.id, m, 0x414E47L);
            double uSpeed = unitHash(seed, track.id, m, 0x53504545L);
            double uRadius = unitHash(seed, track.id, m, 0x524144L);
            double uIntensity = unitHash(seed, track.id, m, 0x494E54L);
            double uLateral = unitHash(seed, track.id, m, 0x4C4154L);
            double angle = Math.toRadians(config.headingSpreadDegrees * scale * (2.0D * uAngle - 1.0D));
            double speedFactor = 1.0D + config.speedPerturbationFraction * scale * (2.0D * uSpeed - 1.0D);
            double speed = baseSpeed * Math.max(0.0D, speedFactor);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double vx = (dirX * cos - dirZ * sin) * speed;
            double vz = (dirX * sin + dirZ * cos) * speed;
            double lateral = config.maxSpreadMeters * 0.05D * scale * (2.0D * uLateral - 1.0D);
            double mx = track.x + perpX * lateral;
            double mz = track.z + perpZ * lateral;
            double radius = track.radiusMeters
                * Math.max(0.1D, 1.0D + config.radiusPerturbationFraction * scale * (2.0D * uRadius - 1.0D));
            float intensity = (float) clamp01(track.intensity + 0.25D * scale * (2.0D * uIntensity - 1.0D));
            double hazard01 = clamp01(track.hazard01 + 0.25D * scale * (2.0D * uIntensity - 1.0D));
            StormTrack memberTrack = withKinematics(track, mx, mz, vx, vz, radius, intensity, hazard01);
            WeatherForecast f = ForecastEngine.forecast(memberTrack, observerX, observerZ, nowSeconds, horizon);
            double xHorizon = mx + vx * horizon;
            double zHorizon = mz + vz * horizon;
            double severity = ForecastEngine.severity01(memberTrack);
            double eta = f.etaSeconds;
            int etaRank = f.basis == ForecastBasis.NOWCAST && eta >= 0.0D ? 1 : 0;
            if (etaRank > 0) {
                sumEta += eta;
                sumEtaSq += eta * eta;
                etaCount++;
                arrivalCount++;
                etaMin = Math.min(etaMin, eta);
                etaMax = Math.max(etaMax, eta);
            }
            HazardLevel level = f.hazard;
            boolean hazardous = level != HazardLevel.NONE && severity >= config.hazardProbabilityThreshold01;
            if (hazardous) hazardCount++;
            if (hazardous && etaRank > 0) impactCount++;
            if (level == HazardLevel.HIGH) severeCount++;
            sumX += xHorizon;
            sumZ += zHorizon;
            sumVx += vx;
            sumVz += vz;
            sumRange += f.rangeBlocks;
            sumSeverity += severity;
            maxSeverity = Math.max(maxSeverity, severity);
            sumConfidence += f.confidence01;
            members.add(
                new EnsembleForecast.Member(
                    track.id,
                    m,
                    mx,
                    mz,
                    vx,
                    vz,
                    radius,
                    intensity,
                    hazard01,
                    xHorizon,
                    zHorizon,
                    eta,
                    f.rangeBlocks,
                    level,
                    f.basis,
                    severity,
                    f.confidence01));
        }
        double inv = 1.0D / Math.max(1, count);
        double meanX = sumX * inv;
        double meanZ = sumZ * inv;
        double meanVx = sumVx * inv;
        double meanVz = sumVz * inv;
        double varXX = 0.0D;
        double varZZ = 0.0D;
        double covXZ = 0.0D;
        for (EnsembleForecast.Member m : members) {
            double dx = m.xAtHorizon - meanX;
            double dz = m.zAtHorizon - meanZ;
            varXX += dx * dx;
            varZZ += dz * dz;
            covXZ += dx * dz;
        }
        varXX = varXX * inv + config.spreadInflation * config.maxSpreadMeters * config.maxSpreadMeters * 0.10D;
        varZZ = varZZ * inv + config.spreadInflation * config.maxSpreadMeters * config.maxSpreadMeters * 0.10D;
        covXZ = covXZ * inv;
        double relaxFactor = Math
            .max(0.10D, 1.0D - config.covarianceRelaxPerSecond * Math.min(600.0D, Math.max(0.0D, horizon)));
        varXX *= relaxFactor;
        varZZ *= relaxFactor;
        covXZ *= relaxFactor;
        double maxVar = config.maxSpreadMeters * config.maxSpreadMeters;
        if (varXX > maxVar) varXX = maxVar;
        if (varZZ > maxVar) varZZ = maxVar;
        double covLimit = Math.sqrt(varXX * varZZ);
        if (covXZ > covLimit) covXZ = covLimit;
        if (covXZ < -covLimit) covXZ = -covLimit;
        double positionSpread = Math.min(config.maxSpreadMeters, Math.sqrt(Math.max(0.0D, varXX + varZZ)));
        double meanEta = etaCount > 0 ? sumEta / etaCount : WeatherForecast.UNKNOWN_ETA_SECONDS;
        double minEta = etaCount > 0 ? etaMin : WeatherForecast.UNKNOWN_ETA_SECONDS;
        double maxEta = etaCount > 0 ? etaMax : WeatherForecast.UNKNOWN_ETA_SECONDS;
        double etaVariance = etaCount > 0 ? Math.max(0.0D, sumEtaSq / etaCount - meanEta * meanEta) : 0.0D;
        double etaStd = Math.sqrt(etaVariance);
        double etaSpread01 = horizon > 0.0D ? clamp01(etaStd / horizon) : 0.0D;
        double spread01 = clamp01(positionSpread / Math.max(1.0D, config.maxSpreadMeters));
        double arrivalProb = count > 0 ? arrivalCount / (double) count : 0.0D;
        double hazardProb = count > 0 ? hazardCount / (double) count : 0.0D;
        double impactProb = count > 0 ? impactCount / (double) count : 0.0D;
        double severeProb = count > 0 ? severeCount / (double) count : 0.0D;
        double meanSeverity = sumSeverity * inv;
        double meanConfidence = sumConfidence * inv;
        String summary = String.format(
            Locale.ROOT,
            "Bounded ensemble %d members: spread %.0f m (%.2f), arrival %.2f, hazard %.2f, impact %.2f, severe %.2f, Pxx/Pxz/Pzz %.0f/%.0f/%.0f m^2; storm-only proxy, no future tornado prediction.",
            count,
            positionSpread,
            spread01,
            arrivalProb,
            hazardProb,
            impactProb,
            severeProb,
            varXX,
            covXZ,
            varZZ);
        EnsembleForecast result = new EnsembleForecast(
            true,
            track.id,
            true,
            nowSeconds,
            horizon,
            nominal,
            members,
            meanX,
            meanZ,
            meanVx,
            meanVz,
            meanEta,
            minEta,
            maxEta,
            etaStd,
            sumRange * inv,
            etaSpread01,
            positionSpread,
            varXX,
            covXZ,
            varZZ,
            spread01,
            arrivalProb,
            hazardProb,
            impactProb,
            severeProb,
            meanSeverity,
            maxSeverity,
            meanConfidence,
            summary);
        generationCount++;
        lastForecast = result;
        return result;
    }

    public synchronized Snapshot snapshot() {
        EnsembleForecast f = lastForecast;
        return new Snapshot(
            config.enabled,
            seed,
            generationCount,
            f == null ? 0L : f.stormId,
            f == null ? 0.0D : f.issuedAtSeconds,
            f == null ? 0 : f.memberCount,
            f == null ? 0.0D : f.positionSpreadMeters,
            f == null ? 0.0D : f.covarianceXXMeters2,
            f == null ? 0.0D : f.covarianceXZMeters2,
            f == null ? 0.0D : f.covarianceZZMeters2,
            f == null ? 0.0D : f.arrivalProbability01,
            f == null ? 0.0D : f.hazardProbability01,
            f == null ? 0.0D : f.impactProbability01,
            f == null ? 0.0D : f.severeProbability01,
            f == null ? 0.0D : f.meanSeverity01,
            f == null ? 0.0D : f.maxSeverity01,
            f == null ? 0.0D : f.meanConfidence01,
            f == null ? 0.0D : f.meanXAtHorizon,
            f == null ? 0.0D : f.meanZAtHorizon,
            f == null ? 0.0D : f.meanEtaSeconds,
            f == null ? 0.0D : f.minEtaSeconds,
            f == null ? 0.0D : f.maxEtaSeconds,
            f == null ? 0.0D : f.etaStdSeconds,
            f == null ? 0.0D : f.etaSpread01);
    }

    public synchronized void restore(Snapshot snapshot) {
        if (snapshot == null) {
            generationCount = 0L;
            lastForecast = null;
            return;
        }
        generationCount = Math.max(0L, snapshot.generationCount);
        // Last forecast diagnostics are restored into a bounded diagnostic-only placeholder result.
        double spread = clamp(snapshot.positionSpreadMeters, 0.0D, config.maxSpreadMeters);
        double covXX = clamp(snapshot.covarianceXXMeters2, 0.0D, config.maxSpreadMeters * config.maxSpreadMeters);
        double covZZ = clamp(snapshot.covarianceZZMeters2, 0.0D, config.maxSpreadMeters * config.maxSpreadMeters);
        double covXZ = clamp(snapshot.covarianceXZMeters2, -Math.sqrt(covXX * covZZ), Math.sqrt(covXX * covZZ));
        WeatherForecast nominal = ForecastEngine.forecast(null, 0.0D, 0.0D, 0.0D, config.horizonSeconds);
        lastForecast = new EnsembleForecast(
            snapshot.enabled,
            snapshot.lastStormId,
            true,
            snapshot.lastIssuedAtSeconds,
            config.horizonSeconds,
            nominal,
            new ArrayList<EnsembleForecast.Member>(),
            snapshot.meanXAtHorizon,
            snapshot.meanZAtHorizon,
            0.0D,
            0.0D,
            snapshot.meanEtaSeconds,
            snapshot.minEtaSeconds,
            snapshot.maxEtaSeconds,
            snapshot.etaStdSeconds,
            0.0D,
            snapshot.etaSpread01,
            spread,
            covXX,
            covXZ,
            covZZ,
            clamp01(spread / Math.max(1.0D, config.maxSpreadMeters)),
            clamp01(snapshot.arrivalProbability01),
            clamp01(snapshot.hazardProbability01),
            clamp01(snapshot.impactProbability01),
            clamp01(snapshot.severeProbability01),
            clamp01(snapshot.meanSeverity01),
            clamp01(snapshot.maxSeverity01),
            clamp01(snapshot.meanConfidence01),
            "Restored bounded ensemble diagnostics.");
    }

    private static StormTrack withKinematics(StormTrack track, double x, double z, double vx, double vz, double radius,
        float intensity, double hazard01) {
        return new StormTrack(
            track.id,
            x,
            z,
            vx,
            vz,
            radius,
            intensity,
            track.mode,
            track.stage,
            track.precipitationType,
            track.remainingSeconds,
            (float) hazard01,
            track.simulated,
            track.moverHand,
            track.mesocycloneStage,
            track.rotation01,
            track.mesocycloneRadiusMeters,
            track.srh0to1,
            track.occlusion01,
            track.hookEcho01,
            track.rfdNotch01,
            track.wallCloud01,
            track.overshootingTop01);
    }

    private static double unitHash(long seed, long stormId, int member, long salt) {
        long x = seed * 0x9E3779B97F4A7C15L ^ stormId * 0xBF58476D1CE4E5B9L
            ^ (long) member * 0x94D049BB133111EBL
            ^ salt;
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= x >>> 33;
        return (x >>> 11) * (1.0D / (1L << 53));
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

    /** Portable optional ensemble diagnostics snapshot. */
    public static final class Snapshot {

        public final boolean enabled;
        public final long seed;
        public final long generationCount;
        public final long lastStormId;
        public final double lastIssuedAtSeconds;
        public final int memberCount;
        public final double positionSpreadMeters;
        public final double covarianceXXMeters2;
        public final double covarianceXZMeters2;
        public final double covarianceZZMeters2;
        public final double arrivalProbability01;
        public final double hazardProbability01;
        public final double impactProbability01;
        public final double severeProbability01;
        public final double meanSeverity01;
        public final double maxSeverity01;
        public final double meanConfidence01;
        public final double meanXAtHorizon;
        public final double meanZAtHorizon;
        public final double meanEtaSeconds;
        public final double minEtaSeconds;
        public final double maxEtaSeconds;
        public final double etaStdSeconds;
        public final double etaSpread01;

        public Snapshot(boolean enabled, long seed, long generationCount, long lastStormId, double lastIssuedAtSeconds,
            int memberCount, double positionSpreadMeters, double covarianceXXMeters2, double covarianceXZMeters2,
            double covarianceZZMeters2, double arrivalProbability01, double hazardProbability01,
            double impactProbability01, double severeProbability01, double meanSeverity01, double maxSeverity01,
            double meanConfidence01, double meanXAtHorizon, double meanZAtHorizon, double meanEtaSeconds,
            double minEtaSeconds, double maxEtaSeconds, double etaStdSeconds, double etaSpread01) {
            this.enabled = enabled;
            this.seed = seed;
            this.generationCount = Math.max(0L, generationCount);
            this.lastStormId = lastStormId;
            this.lastIssuedAtSeconds = lastIssuedAtSeconds;
            this.memberCount = memberCount;
            this.positionSpreadMeters = positionSpreadMeters;
            this.covarianceXXMeters2 = covarianceXXMeters2;
            this.covarianceXZMeters2 = covarianceXZMeters2;
            this.covarianceZZMeters2 = covarianceZZMeters2;
            this.arrivalProbability01 = arrivalProbability01;
            this.hazardProbability01 = hazardProbability01;
            this.impactProbability01 = impactProbability01;
            this.severeProbability01 = severeProbability01;
            this.meanSeverity01 = meanSeverity01;
            this.maxSeverity01 = maxSeverity01;
            this.meanConfidence01 = meanConfidence01;
            this.meanXAtHorizon = meanXAtHorizon;
            this.meanZAtHorizon = meanZAtHorizon;
            this.meanEtaSeconds = meanEtaSeconds;
            this.minEtaSeconds = minEtaSeconds;
            this.maxEtaSeconds = maxEtaSeconds;
            this.etaStdSeconds = etaStdSeconds;
            this.etaSpread01 = etaSpread01;
        }
    }
}
