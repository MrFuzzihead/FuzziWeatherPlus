package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * Forecast-derived probabilistic predictive warning lifecycle for M6.3e, separate from observed-hazard WarningMonitor.
 * Driven by bounded EnsembleForecast impact/severe probabilities and confidence with issue/update/expire/cooldowns.
 * Never emits tornado-genesis/path/EF/ETA predictions and never touches Minecraft sirens/HUD/commands.
 */
public final class PredictiveWarningMonitor {

    private final PredictiveWarningConfig config;
    private final List<PredictiveWarning> warnings = new ArrayList<PredictiveWarning>();
    private final Map<String, Double> lastIssueTimes = new LinkedHashMap<String, Double>();
    private long nextId = 1L;
    private double timeSeconds;
    private int issueCount;
    private int updateCount;
    private int expireCount;

    public PredictiveWarningMonitor(PredictiveWarningConfig config) {
        this.config = config == null ? PredictiveWarningConfig.defaults() : config;
    }

    public PredictiveWarningConfig config() {
        return config;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public int issueCount() {
        return issueCount;
    }

    public int updateCount() {
        return updateCount;
    }

    public int expireCount() {
        return expireCount;
    }

    public synchronized void update(double nowSeconds, List<EnsembleForecast> forecasts) {
        if (!config.enabled) return;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        timeSeconds = now;
        expireOld(now);
        if (forecasts == null) return;
        for (EnsembleForecast forecast : forecasts) {
            if (forecast == null || !forecast.enabled || !forecast.simulated || forecast.nominal == null) continue;
            double probability = forecast.impactProbability01;
            if (probability < config.minProbability01) continue;
            double confidence = ObservedHazard.clamp01(0.6D * probability + 0.4D * forecast.meanConfidence01);
            if (confidence < config.minConfidence01) continue;
            if (forecast.nominal.basis == com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis.UNKNOWN
                || forecast.nominal.basis == com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis.OUTLOOK) {
                continue;
            }
            double lead = forecast.meanEtaSeconds >= 0.0D ? forecast.meanEtaSeconds : forecast.horizonSeconds;
            if (lead > config.maxLeadSeconds) lead = config.maxLeadSeconds;
            HazardType hazardType = typeFor(forecast);
            double centerX = forecast.meanXAtHorizon;
            double centerZ = forecast.meanZAtHorizon;
            double radius = Math.max(10.0D, forecast.nominal.rangeBlocks * 0.25D + forecast.positionSpreadMeters);
            radius = Math.min(20000.0D, radius);
            PredictiveWarning existing = findActive(forecast.stormId, hazardType, now);
            if (existing == null) {
                String key = forecast.stormId + ":" + hazardType.name();
                Double last = lastIssueTimes.get(key);
                if (last != null && now - last.doubleValue() < config.issueCooldownSeconds) continue;
                long id = nextId++;
                double expires = Math
                    .min(now + config.maxLeadSeconds, now + Math.max(config.warningDurationSeconds, lead));
                PredictiveWarning warning = new PredictiveWarning(
                    id,
                    forecast.stormId,
                    hazardType,
                    WarningState.ISSUED,
                    probability,
                    confidence,
                    centerX,
                    centerZ,
                    radius,
                    now,
                    now,
                    expires,
                    lead,
                    true,
                    0,
                    summary(forecast, hazardType, probability, confidence, lead));
                warnings.add(warning);
                lastIssueTimes.put(key, Double.valueOf(now));
                issueCount++;
            } else if (now - existing.updatedAtSeconds >= config.updateCooldownSeconds) {
                double expires = Math.min(
                    now + config.maxLeadSeconds,
                    Math.max(existing.expiresAtSeconds, now + Math.max(config.warningDurationSeconds, lead)));
                PredictiveWarning updated = new PredictiveWarning(
                    existing.id,
                    forecast.stormId,
                    hazardType,
                    WarningState.UPDATED,
                    probability,
                    confidence,
                    centerX,
                    centerZ,
                    radius,
                    existing.issuedAtSeconds,
                    now,
                    expires,
                    lead,
                    true,
                    existing.transitions + 1,
                    summary(forecast, hazardType, probability, confidence, lead));
                replace(existing.id, updated);
                updateCount++;
            }
        }
        enforceCap();
    }

    private void expireOld(double now) {
        for (int i = 0; i < warnings.size(); i++) {
            PredictiveWarning warning = warnings.get(i);
            if (warning.active && now > warning.expiresAtSeconds) {
                warnings.set(
                    i,
                    new PredictiveWarning(
                        warning.id,
                        warning.sourceStormId,
                        warning.type,
                        WarningState.EXPIRED,
                        warning.probability01,
                        warning.confidence01,
                        warning.centerX,
                        warning.centerZ,
                        warning.radiusMeters,
                        warning.issuedAtSeconds,
                        warning.updatedAtSeconds,
                        warning.expiresAtSeconds,
                        warning.leadTimeSeconds,
                        false,
                        warning.transitions,
                        warning.summary));
                expireCount++;
            }
        }
    }

    private PredictiveWarning findActive(long stormId, HazardType type, double now) {
        for (PredictiveWarning warning : warnings) {
            if (warning.active && warning.sourceStormId == stormId && warning.type == type && warning.isActiveAt(now)) {
                return warning;
            }
        }
        return null;
    }

    private void replace(long id, PredictiveWarning replacement) {
        for (int i = 0; i < warnings.size(); i++) {
            if (warnings.get(i).id == id) {
                warnings.set(i, replacement);
                return;
            }
        }
    }

    private void enforceCap() {
        while (warnings.size() > config.maxWarnings) {
            int remove = -1;
            for (int i = 0; i < warnings.size(); i++) {
                if (!warnings.get(i).active) {
                    remove = i;
                    break;
                }
            }
            if (remove < 0) remove = 0;
            warnings.remove(remove);
        }
    }

    private static HazardType typeFor(EnsembleForecast forecast) {
        if (forecast.nominal.mode == StormMode.BOW_ECHO || forecast.nominal.mode == StormMode.SQUALL_LINE
            || forecast.nominal.mode == StormMode.MCS) {
            return HazardType.DOWNBURST_WIND;
        }
        if (forecast.nominal.precipitationType == PrecipitationType.RAIN) {
            return HazardType.HEAVY_RAIN_FLASH_FLOOD;
        }
        return HazardType.DOWNBURST_WIND;
    }

    private static String summary(EnsembleForecast forecast, HazardType type, double probability, double confidence,
        double lead) {
        return String.format(
            Locale.ROOT,
            "Predictive %s warning: storm=%d probability=%.2f confidence=%.2f lead=%.0fs spread=%.0fm hazard=%s; forecast-derived proxy only, no future tornado prediction.",
            type.name(),
            forecast.stormId,
            probability,
            confidence,
            lead,
            forecast.positionSpreadMeters,
            forecast.nominal.hazard.name());
    }

    public synchronized List<PredictiveWarning> activeWarnings(double nowSeconds) {
        List<PredictiveWarning> result = new ArrayList<PredictiveWarning>();
        for (PredictiveWarning warning : warnings) {
            if (warning.isActiveAt(nowSeconds)) result.add(warning);
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized List<PredictiveWarning> warnings() {
        return Collections.unmodifiableList(new ArrayList<PredictiveWarning>(warnings));
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(
            config.enabled,
            timeSeconds,
            nextId,
            issueCount,
            updateCount,
            expireCount,
            new ArrayList<PredictiveWarning>(warnings),
            new LinkedHashMap<String, Double>(lastIssueTimes));
    }

    public synchronized void restore(Snapshot snapshot) {
        warnings.clear();
        lastIssueTimes.clear();
        if (snapshot == null || !config.enabled) {
            timeSeconds = 0.0D;
            nextId = 1L;
            issueCount = 0;
            updateCount = 0;
            expireCount = 0;
            return;
        }
        timeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.timeSeconds));
        nextId = Math.max(1L, snapshot.nextId);
        issueCount = Math.max(0, snapshot.issueCount);
        updateCount = Math.max(0, snapshot.updateCount);
        expireCount = Math.max(0, snapshot.expireCount);
        if (snapshot.warnings != null) {
            for (PredictiveWarning warning : snapshot.warnings) {
                if (warning != null && warnings.size() < config.maxWarnings) {
                    warnings.add(
                        new PredictiveWarning(
                            warning.id,
                            warning.sourceStormId,
                            warning.type,
                            warning.state,
                            warning.probability01,
                            warning.confidence01,
                            warning.centerX,
                            warning.centerZ,
                            warning.radiusMeters,
                            warning.issuedAtSeconds,
                            warning.updatedAtSeconds,
                            warning.expiresAtSeconds,
                            warning.leadTimeSeconds,
                            warning.active,
                            warning.transitions,
                            warning.summary));
                }
            }
        }
        if (snapshot.lastIssueTimes != null) {
            for (Map.Entry<String, Double> entry : snapshot.lastIssueTimes.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null
                    && Double.isFinite(
                        entry.getValue()
                            .doubleValue())) {
                    lastIssueTimes.put(entry.getKey(), entry.getValue());
                }
            }
        }
    }

    public static final class Snapshot {

        public final boolean enabled;
        public final double timeSeconds;
        public final long nextId;
        public final int issueCount;
        public final int updateCount;
        public final int expireCount;
        public final List<PredictiveWarning> warnings;
        public final Map<String, Double> lastIssueTimes;

        public Snapshot(boolean enabled, double timeSeconds, long nextId, int issueCount, int updateCount,
            int expireCount, List<PredictiveWarning> warnings, Map<String, Double> lastIssueTimes) {
            this.enabled = enabled;
            this.timeSeconds = timeSeconds;
            this.nextId = nextId;
            this.issueCount = issueCount;
            this.updateCount = updateCount;
            this.expireCount = expireCount;
            this.warnings = warnings == null ? Collections.<PredictiveWarning>emptyList()
                : Collections.unmodifiableList(new ArrayList<PredictiveWarning>(warnings));
            this.lastIssueTimes = lastIssueTimes == null ? Collections.<String, Double>emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<String, Double>(lastIssueTimes));
        }
    }
}
