package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/**
 * Deterministic forecast/warning verification and hindcast recorder. Forecasts are compared with observed storm
 * arrivals and warnings against observed hazard footprints. Offscreen/paused storms never resolve as hits; missing
 * data resolves honestly as no-arrival/unknown rather than inventing ETA.
 */
public final class VerificationMonitor {

    public static final String OUTCOME_PENDING = "PENDING";
    public static final String OUTCOME_HIT = "HIT";
    public static final String OUTCOME_FALSE_ALARM = "FALSE_ALARM";
    public static final String OUTCOME_OUTLOOK = "OUTLOOK";
    public static final String OUTCOME_UNKNOWN = "UNKNOWN";
    public static final String OUTCOME_VERIFIED = "VERIFIED";

    private final VerificationConfig config;
    private final List<ForecastRecord> forecasts = new ArrayList<ForecastRecord>();
    private final List<WarningRecord> warningRecords = new ArrayList<WarningRecord>();
    private final Set<Long> arrivedStormIds = new LinkedHashSet<Long>();
    private final Set<Long> missedHazardIds = new LinkedHashSet<Long>();
    private long nextId = 1L;
    private double timeSeconds;
    private int forecastMisses;
    private int warningMisses;

    public VerificationMonitor(VerificationConfig config) {
        if (config == null) throw new IllegalArgumentException("config");
        this.config = config;
    }

    public VerificationConfig config() {
        return config;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public ForecastRecord recordForecast(StormTrack track, double observerX, double observerZ, double nowSeconds,
        double horizonSeconds) {
        if (!config.enabled || track == null) return null;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        this.timeSeconds = now;
        WeatherForecast forecast = ForecastEngine.forecast(track, observerX, observerZ, now, horizonSeconds);
        ForecastRecord record = new ForecastRecord(
            nextId++,
            track.id,
            now,
            observerX,
            observerZ,
            forecast.horizonSeconds,
            forecast.basis,
            forecast.hazard,
            forecast.bearingDegrees,
            forecast.rangeBlocks,
            forecast.etaSeconds,
            forecast.confidence01,
            track.simulated,
            false,
            OUTCOME_PENDING,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN);
        forecasts.add(record);
        enforceForecastCap();
        return record;
    }

    public WarningRecord recordWarning(WarningAlert warning, double nowSeconds) {
        if (!config.enabled || warning == null) return null;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        this.timeSeconds = now;
        for (int i = 0; i < warningRecords.size(); i++) {
            WarningRecord existing = warningRecords.get(i);
            if (existing.warningId != warning.id) continue;
            if (existing.resolved) return existing;
            WarningRecord updated = new WarningRecord(
                existing.id,
                warning.id,
                warning.type,
                warning.severity,
                warning.centerX,
                warning.centerZ,
                warning.radiusMeters,
                warning.confidence01,
                existing.issuedAtSeconds,
                warning.expiresAtSeconds,
                false,
                OUTCOME_PENDING,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN);
            warningRecords.set(i, updated);
            return updated;
        }
        WarningRecord record = new WarningRecord(
            nextId++,
            warning.id,
            warning.type,
            warning.severity,
            warning.centerX,
            warning.centerZ,
            warning.radiusMeters,
            warning.confidence01,
            warning.issuedAtSeconds,
            warning.expiresAtSeconds,
            false,
            OUTCOME_PENDING,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN);
        warningRecords.add(record);
        enforceWarningCap();
        return record;
    }

    /**
     * Observes current storms and active hazards. Resolves forecast hits, false alarms, no-arrival outlooks, warning
     * verifications/false alarms and counts storm/warning misses deterministically.
     */
    public void observe(double nowSeconds, List<Storm> storms, List<ObservedHazard> hazards) {
        observe(nowSeconds, storms, hazards, true);
    }

    /**
     * Observes current storms and active hazards, optionally suppressing unconfigured warning-miss accounting while
     * still using active hazard evidence for warning verification/outcomes.
     */
    public void observe(double nowSeconds, List<Storm> storms, List<ObservedHazard> hazards,
        boolean countWarningMisses) {
        if (!config.enabled) return;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        this.timeSeconds = now;
        List<Storm> safeStorms = storms == null ? Collections.<Storm>emptyList() : storms;
        Map<Long, Storm> stormsById = new LinkedHashMap<Long, Storm>();
        for (Storm storm : safeStorms) {
            if (storm != null) stormsById.put(Long.valueOf(storm.id()), storm);
        }

        // Resolve forecast records against current storm state.
        for (int i = 0; i < forecasts.size(); i++) {
            ForecastRecord record = forecasts.get(i);
            if (record.resolved) continue;
            Storm storm = stormsById.get(Long.valueOf(record.stormId));
            if (record.basis == ForecastBasis.NOWCAST && record.simulated
                && storm != null
                && storm.active()
                && storm.simulated()) {
                double range = Math.hypot(storm.x() - record.observerX, storm.z() - record.observerZ);
                if (range <= storm.radiusMeters() + config.rangeToleranceMeters + 1.0E-9D) {
                    double lead = now - record.issuedAtSeconds;
                    double etaError = record.etaSeconds >= 0.0D ? now - (record.issuedAtSeconds + record.etaSeconds)
                        : Double.NaN;
                    double rangeError = Math.abs(range - record.rangeBlocks);
                    double brier = square(record.confidence01 - 1.0D);
                    forecasts.set(i, record.resolve(OUTCOME_HIT, now, now, lead, etaError, rangeError, brier));
                    continue;
                }
            }
            if (now > resolutionDeadline(record)) {
                if (record.basis == ForecastBasis.NOWCAST) {
                    double brier = square(record.confidence01);
                    forecasts.set(
                        i,
                        record
                            .resolve(OUTCOME_FALSE_ALARM, Double.NaN, now, Double.NaN, Double.NaN, Double.NaN, brier));
                } else if (record.basis == ForecastBasis.OUTLOOK) {
                    forecasts.set(
                        i,
                        record
                            .resolve(OUTCOME_OUTLOOK, Double.NaN, now, Double.NaN, Double.NaN, Double.NaN, Double.NaN));
                } else {
                    forecasts.set(
                        i,
                        record
                            .resolve(OUTCOME_UNKNOWN, Double.NaN, now, Double.NaN, Double.NaN, Double.NaN, Double.NaN));
                }
            }
        }

        List<ObservedHazard> safeHazards = hazards == null ? Collections.<ObservedHazard>emptyList() : hazards;
        List<ObservedHazard> activeHazards = new ArrayList<ObservedHazard>();
        for (ObservedHazard hazard : safeHazards) {
            if (hazard != null && hazard.isActiveAt(now)) activeHazards.add(hazard);
        }

        // Warning verification: active hazard overlap inside warning lifetime is a verified hit; expiry without a
        // matching observed hazard is a false alarm.
        for (int i = 0; i < warningRecords.size(); i++) {
            WarningRecord record = warningRecords.get(i);
            if (record.resolved) continue;
            boolean matched = false;
            if (now > record.issuedAtSeconds + 1.0E-9D && now <= record.expiresAtSeconds + 1.0E-9D) {
                for (ObservedHazard hazard : activeHazards) {
                    if (record.overlaps(hazard)) {
                        matched = true;
                        break;
                    }
                }
            }
            if (matched) {
                double lead = now - record.issuedAtSeconds;
                double brier = square(record.confidence01 - 1.0D);
                warningRecords.set(i, record.resolve(OUTCOME_VERIFIED, now, now, lead, brier));
            } else if (now > record.expiresAtSeconds + config.arrivalToleranceSeconds) {
                double brier = square(record.confidence01);
                warningRecords.set(i, record.resolve(OUTCOME_FALSE_ALARM, Double.NaN, now, Double.NaN, brier));
            }
        }

        // Active hazard without any active/covering warning counts once per hazard as a warning miss.
        if (!countWarningMisses) return;
        for (ObservedHazard hazard : activeHazards) {
            boolean covered = false;
            for (WarningRecord record : warningRecords) {
                if (record.type != hazard.type) continue;
                if (record.issuedAtSeconds > now + 1.0E-9D || record.expiresAtSeconds + 1.0E-9D < now) continue;
                if (record.overlaps(hazard)) {
                    covered = true;
                    break;
                }
            }
            if (!covered && missedHazardIds.add(Long.valueOf(hazard.id))) {
                warningMisses++;
            }
        }
    }

    public void observe(double nowSeconds, double observerX, double observerZ, List<Storm> storms,
        List<ObservedHazard> hazards) {
        observe(nowSeconds, observerX, observerZ, storms, hazards, true);
    }

    public void observe(double nowSeconds, double observerX, double observerZ, List<Storm> storms,
        List<ObservedHazard> hazards, boolean countWarningMisses) {
        if (!config.enabled) return;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        List<Storm> safeStorms = storms == null ? Collections.<Storm>emptyList() : storms;
        for (Storm storm : safeStorms) {
            if (storm == null || !storm.active() || !storm.simulated()) continue;
            double range = Math.hypot(storm.x() - observerX, storm.z() - observerZ);
            if (range <= storm.radiusMeters() + config.rangeToleranceMeters + 1.0E-9D) {
                checkArrivalMiss(storm.id(), now);
            }
        }
        observe(nowSeconds, storms, hazards, countWarningMisses);
    }

    private void checkArrivalMiss(long stormId, double now) {
        if (!arrivedStormIds.add(Long.valueOf(stormId))) return;
        boolean predicted = false;
        for (ForecastRecord record : forecasts) {
            if (record.stormId != stormId || record.basis != ForecastBasis.NOWCAST || record.etaSeconds < 0.0D) {
                continue;
            }
            double arrivesBy = resolutionDeadline(record);
            if (record.issuedAtSeconds <= now + 1.0E-9D && arrivesBy + 1.0E-9D >= now) {
                predicted = true;
                break;
            }
        }
        if (!predicted) forecastMisses++;
    }

    private double resolutionDeadline(ForecastRecord record) {
        double deadline = record.issuedAtSeconds + record.horizonSeconds + config.arrivalToleranceSeconds;
        if (record.etaSeconds >= 0.0D) {
            deadline = Math.max(deadline, record.issuedAtSeconds + record.etaSeconds + config.etaToleranceSeconds);
        }
        return deadline;
    }

    private void enforceForecastCap() {
        while (forecasts.size() > config.maxForecastRecords) {
            int removeIndex = -1;
            for (int i = 0; i < forecasts.size(); i++) {
                if (forecasts.get(i).resolved) {
                    removeIndex = i;
                    break;
                }
            }
            if (removeIndex < 0) removeIndex = 0;
            forecasts.remove(removeIndex);
        }
    }

    private void enforceWarningCap() {
        while (warningRecords.size() > config.maxWarningRecords) {
            int removeIndex = -1;
            for (int i = 0; i < warningRecords.size(); i++) {
                if (warningRecords.get(i).resolved) {
                    removeIndex = i;
                    break;
                }
            }
            if (removeIndex < 0) removeIndex = 0;
            warningRecords.remove(removeIndex);
        }
    }

    public List<ForecastRecord> forecastRecords() {
        return Collections.unmodifiableList(new ArrayList<ForecastRecord>(forecasts));
    }

    public List<WarningRecord> warningRecords() {
        return Collections.unmodifiableList(new ArrayList<WarningRecord>(warningRecords));
    }

    public int forecastMisses() {
        return forecastMisses;
    }

    public int warningMisses() {
        return warningMisses;
    }

    public VerificationSummary summary() {
        int forecastResolved = 0;
        int forecastPending = 0;
        int hits = 0;
        int falseAlarms = 0;
        int unknown = 0;
        double brierSum = 0.0D;
        int brierCount = 0;
        double etaAbsSum = 0.0D;
        int etaCount = 0;
        double rangeAbsSum = 0.0D;
        int rangeCount = 0;
        double leadSum = 0.0D;
        int leadCount = 0;
        for (ForecastRecord record : forecasts) {
            if (!record.resolved) {
                forecastPending++;
                continue;
            }
            forecastResolved++;
            if (OUTCOME_HIT.equals(record.outcome)) {
                hits++;
                if (Double.isFinite(record.etaErrorSeconds)) {
                    etaAbsSum += Math.abs(record.etaErrorSeconds);
                    etaCount++;
                }
                if (Double.isFinite(record.rangeErrorMeters)) {
                    rangeAbsSum += record.rangeErrorMeters;
                    rangeCount++;
                }
                if (Double.isFinite(record.leadTimeSeconds)) {
                    leadSum += record.leadTimeSeconds;
                    leadCount++;
                }
            } else if (OUTCOME_FALSE_ALARM.equals(record.outcome)) {
                falseAlarms++;
            } else {
                unknown++;
            }
            if (Double.isFinite(record.brierComponent)) {
                brierSum += record.brierComponent;
                brierCount++;
            }
        }
        int warningResolved = 0;
        int warningHits = 0;
        int warningFalseAlarms = 0;
        double warningBrierSum = 0.0D;
        int warningBrierCount = 0;
        double warningLeadSum = 0.0D;
        int warningLeadCount = 0;
        for (WarningRecord record : warningRecords) {
            if (!record.resolved) continue;
            warningResolved++;
            if (OUTCOME_VERIFIED.equals(record.outcome)) {
                warningHits++;
                if (Double.isFinite(record.leadTimeSeconds)) {
                    warningLeadSum += record.leadTimeSeconds;
                    warningLeadCount++;
                }
            } else if (OUTCOME_FALSE_ALARM.equals(record.outcome)) {
                warningFalseAlarms++;
            }
            if (Double.isFinite(record.brierComponent)) {
                warningBrierSum += record.brierComponent;
                warningBrierCount++;
            }
        }
        int eventCount = hits + falseAlarms;
        double hitRate = eventCount > 0 ? hits / (double) eventCount : Double.NaN;
        double falseAlarmRate = eventCount > 0 ? falseAlarms / (double) eventCount : Double.NaN;
        double missRate = (hits + forecastMisses) > 0 ? forecastMisses / (double) (hits + forecastMisses) : Double.NaN;
        double brier = brierCount > 0 ? brierSum / brierCount : Double.NaN;
        double etaMae = etaCount > 0 ? etaAbsSum / etaCount : Double.NaN;
        double rangeMae = rangeCount > 0 ? rangeAbsSum / rangeCount : Double.NaN;
        double leadMean = leadCount > 0 ? leadSum / leadCount : Double.NaN;
        int warningEventCount = warningHits + warningFalseAlarms;
        double warningHitRate = warningEventCount > 0 ? warningHits / (double) warningEventCount : Double.NaN;
        double warningFalseAlarmRate = warningEventCount > 0 ? warningFalseAlarms / (double) warningEventCount
            : Double.NaN;
        double warningBrier = warningBrierCount > 0 ? warningBrierSum / warningBrierCount : Double.NaN;
        double warningLeadMean = warningLeadCount > 0 ? warningLeadSum / warningLeadCount : Double.NaN;
        return new VerificationSummary(
            forecasts.size(),
            forecastResolved,
            forecastPending,
            hits,
            falseAlarms,
            forecastMisses,
            unknown,
            hitRate,
            falseAlarmRate,
            missRate,
            brier,
            etaMae,
            rangeMae,
            leadMean,
            warningRecords.size(),
            warningResolved,
            warningHits,
            warningFalseAlarms,
            warningMisses,
            warningHitRate,
            warningFalseAlarmRate,
            warningBrier,
            warningLeadMean);
    }

    public Snapshot snapshot() {
        return new Snapshot(
            timeSeconds,
            nextId,
            forecastMisses,
            warningMisses,
            forecasts,
            warningRecords,
            arrivedStormIds,
            missedHazardIds);
    }

    public void restore(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        if (!Double.isFinite(snapshot.timeSeconds) || snapshot.timeSeconds < 0.0D) {
            throw new IllegalArgumentException("verification snapshot time must be finite and non-negative");
        }
        if (snapshot.nextId < 1L || snapshot.forecastMisses < 0 || snapshot.warningMisses < 0) {
            throw new IllegalArgumentException("verification snapshot counters are invalid");
        }
        if (snapshot.forecasts == null || snapshot.warningRecords == null
            || snapshot.arrivedStormIds == null
            || snapshot.missedHazardIds == null) {
            throw new IllegalArgumentException("verification snapshot collections must not be null");
        }
        if (snapshot.forecasts.size() > config.maxForecastRecords * 4
            || snapshot.warningRecords.size() > config.maxWarningRecords * 4) {
            throw new IllegalArgumentException("verification snapshot exceeds bounded capacity");
        }
        List<ForecastRecord> validatedForecasts = new ArrayList<ForecastRecord>();
        for (ForecastRecord record : snapshot.forecasts) {
            if (record == null) throw new IllegalArgumentException("verification snapshot contains null forecast");
            record.validate();
            validatedForecasts.add(record);
        }
        List<WarningRecord> validatedWarnings = new ArrayList<WarningRecord>();
        for (WarningRecord record : snapshot.warningRecords) {
            if (record == null) throw new IllegalArgumentException("verification snapshot contains null warning");
            record.validate();
            validatedWarnings.add(record);
        }
        Set<Long> validatedArrived = new LinkedHashSet<Long>();
        for (Long id : snapshot.arrivedStormIds) {
            if (id == null) throw new IllegalArgumentException("verification snapshot contains null storm id");
            validatedArrived.add(id);
        }
        Set<Long> validatedMissed = new LinkedHashSet<Long>();
        for (Long id : snapshot.missedHazardIds) {
            if (id == null) throw new IllegalArgumentException("verification snapshot contains null hazard id");
            validatedMissed.add(id);
        }
        forecasts.clear();
        forecasts.addAll(validatedForecasts);
        warningRecords.clear();
        warningRecords.addAll(validatedWarnings);
        arrivedStormIds.clear();
        arrivedStormIds.addAll(validatedArrived);
        missedHazardIds.clear();
        missedHazardIds.addAll(validatedMissed);
        this.timeSeconds = snapshot.timeSeconds;
        this.nextId = snapshot.nextId;
        this.forecastMisses = snapshot.forecastMisses;
        this.warningMisses = snapshot.warningMisses;
    }

    private static double square(double value) {
        return value * value;
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }

    public static final class ForecastRecord {

        public final long id;
        public final long stormId;
        public final double issuedAtSeconds;
        public final double observerX;
        public final double observerZ;
        public final double horizonSeconds;
        public final ForecastBasis basis;
        public final HazardLevel hazard;
        public final double bearingDegrees;
        public final double rangeBlocks;
        public final double etaSeconds;
        public final double confidence01;
        public final boolean simulated;
        public final boolean resolved;
        public final String outcome;
        public final double observedArrivalSeconds;
        public final double resolvedAtSeconds;
        public final double leadTimeSeconds;
        public final double etaErrorSeconds;
        public final double rangeErrorMeters;
        public final double brierComponent;

        public ForecastRecord(long id, long stormId, double issuedAtSeconds, double observerX, double observerZ,
            double horizonSeconds, ForecastBasis basis, HazardLevel hazard, double bearingDegrees, double rangeBlocks,
            double etaSeconds, double confidence01, boolean simulated, boolean resolved, String outcome,
            double observedArrivalSeconds, double resolvedAtSeconds, double leadTimeSeconds, double etaErrorSeconds,
            double rangeErrorMeters, double brierComponent) {
            this.id = id;
            this.stormId = stormId;
            this.issuedAtSeconds = issuedAtSeconds;
            this.observerX = observerX;
            this.observerZ = observerZ;
            this.horizonSeconds = horizonSeconds;
            this.basis = basis == null ? ForecastBasis.UNKNOWN : basis;
            this.hazard = hazard == null ? HazardLevel.NONE : hazard;
            this.bearingDegrees = bearingDegrees;
            this.rangeBlocks = rangeBlocks;
            this.etaSeconds = etaSeconds;
            this.confidence01 = confidence01;
            this.simulated = simulated;
            this.resolved = resolved;
            this.outcome = outcome == null ? OUTCOME_PENDING : outcome;
            this.observedArrivalSeconds = observedArrivalSeconds;
            this.resolvedAtSeconds = resolvedAtSeconds;
            this.leadTimeSeconds = leadTimeSeconds;
            this.etaErrorSeconds = etaErrorSeconds;
            this.rangeErrorMeters = rangeErrorMeters;
            this.brierComponent = brierComponent;
        }

        ForecastRecord resolve(String nextOutcome, double arrival, double resolvedAt, double lead, double etaError,
            double rangeError, double brier) {
            return new ForecastRecord(
                id,
                stormId,
                issuedAtSeconds,
                observerX,
                observerZ,
                horizonSeconds,
                basis,
                hazard,
                bearingDegrees,
                rangeBlocks,
                etaSeconds,
                confidence01,
                simulated,
                true,
                nextOutcome,
                arrival,
                resolvedAt,
                lead,
                etaError,
                rangeError,
                brier);
        }

        void validate() {
            if (id < 0L) throw new IllegalArgumentException("forecast record id must be non-negative");
            if (!Double.isFinite(issuedAtSeconds) || !Double.isFinite(observerX)
                || !Double.isFinite(observerZ)
                || !Double.isFinite(horizonSeconds)
                || !Double.isFinite(bearingDegrees)
                || !Double.isFinite(rangeBlocks)
                || !Double.isFinite(confidence01)) {
                throw new IllegalArgumentException("forecast record contains non-finite required state");
            }
            if (!Double.isFinite(etaSeconds) && etaSeconds != -1.0D) {
                throw new IllegalArgumentException("forecast record contains invalid eta");
            }
            if (resolved && outcome == null) throw new IllegalArgumentException("resolved forecast needs outcome");
        }
    }

    public static final class WarningRecord {

        public final long id;
        public final long warningId;
        public final HazardType type;
        public final HazardSeverity severity;
        public final double centerX;
        public final double centerZ;
        public final double radiusMeters;
        public final double confidence01;
        public final double issuedAtSeconds;
        public final double expiresAtSeconds;
        public final boolean resolved;
        public final String outcome;
        public final double observedAtSeconds;
        public final double resolvedAtSeconds;
        public final double leadTimeSeconds;
        public final double brierComponent;

        public WarningRecord(long id, long warningId, HazardType type, HazardSeverity severity, double centerX,
            double centerZ, double radiusMeters, double confidence01, double issuedAtSeconds, double expiresAtSeconds,
            boolean resolved, String outcome, double observedAtSeconds, double resolvedAtSeconds,
            double leadTimeSeconds, double brierComponent) {
            this.id = id;
            this.warningId = warningId;
            this.type = type == null ? HazardType.DOWNBURST_WIND : type;
            this.severity = severity == null ? HazardSeverity.NONE : severity;
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.radiusMeters = radiusMeters;
            this.confidence01 = confidence01;
            this.issuedAtSeconds = issuedAtSeconds;
            this.expiresAtSeconds = expiresAtSeconds;
            this.resolved = resolved;
            this.outcome = outcome == null ? OUTCOME_PENDING : outcome;
            this.observedAtSeconds = observedAtSeconds;
            this.resolvedAtSeconds = resolvedAtSeconds;
            this.leadTimeSeconds = leadTimeSeconds;
            this.brierComponent = brierComponent;
        }

        WarningRecord resolve(String nextOutcome, double observedAt, double resolvedAt, double lead, double brier) {
            return new WarningRecord(
                id,
                warningId,
                type,
                severity,
                centerX,
                centerZ,
                radiusMeters,
                confidence01,
                issuedAtSeconds,
                expiresAtSeconds,
                true,
                nextOutcome,
                observedAt,
                resolvedAt,
                lead,
                brier);
        }

        boolean overlaps(ObservedHazard hazard) {
            if (hazard == null || hazard.type != type) return false;
            return Math.hypot(hazard.centerX - centerX, hazard.centerZ - centerZ)
                <= radiusMeters + hazard.radiusMeters + 1.0E-9D;
        }

        void validate() {
            if (id < 0L || warningId < 0L) throw new IllegalArgumentException("warning record ids invalid");
            if (!Double.isFinite(centerX) || !Double.isFinite(centerZ)
                || !Double.isFinite(radiusMeters)
                || !Double.isFinite(confidence01)
                || !Double.isFinite(issuedAtSeconds)
                || !Double.isFinite(expiresAtSeconds)) {
                throw new IllegalArgumentException("warning record contains non-finite required state");
            }
        }
    }

    public static final class Snapshot {

        public final double timeSeconds;
        public final long nextId;
        public final int forecastMisses;
        public final int warningMisses;
        public final List<ForecastRecord> forecasts;
        public final List<WarningRecord> warningRecords;
        public final List<Long> arrivedStormIds;
        public final List<Long> missedHazardIds;

        public Snapshot(double timeSeconds, long nextId, int forecastMisses, int warningMisses,
            List<ForecastRecord> forecasts, List<WarningRecord> warningRecords, Set<Long> arrivedStormIds,
            Set<Long> missedHazardIds) {
            this.timeSeconds = timeSeconds;
            this.nextId = nextId;
            this.forecastMisses = forecastMisses;
            this.warningMisses = warningMisses;
            this.forecasts = forecasts == null ? null
                : Collections.unmodifiableList(new ArrayList<ForecastRecord>(forecasts));
            this.warningRecords = warningRecords == null ? null
                : Collections.unmodifiableList(new ArrayList<WarningRecord>(warningRecords));
            this.arrivedStormIds = arrivedStormIds == null ? null
                : Collections.unmodifiableList(new ArrayList<Long>(arrivedStormIds));
            this.missedHazardIds = missedHazardIds == null ? null
                : Collections.unmodifiableList(new ArrayList<Long>(missedHazardIds));
        }
    }
}
