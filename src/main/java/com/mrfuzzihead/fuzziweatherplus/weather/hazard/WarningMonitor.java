package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Deterministic warning/alert lifecycle driven only by observed/current hazards. Supports issue, update, expiry and
 * per-source cooldowns; paused/offscreen state produces no observed hazards and therefore no invented warnings.
 */
public final class WarningMonitor {

    private final WarningConfig config;
    private final List<WarningAlert> warnings = new ArrayList<WarningAlert>();
    private final Map<String, Double> lastIssueTimes = new LinkedHashMap<String, Double>();
    private long nextId = 1L;
    private double timeSeconds;
    private int issueCount;
    private int updateCount;
    private int expireCount;

    public WarningMonitor(WarningConfig config) {
        if (config == null) throw new IllegalArgumentException("config");
        this.config = config;
    }

    public WarningConfig config() {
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

    public void update(double nowSeconds, List<ObservedHazard> hazards) {
        if (!config.enabled) return;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        this.timeSeconds = now;
        expireOld(now);
        List<ObservedHazard> active = hazards == null ? Collections.<ObservedHazard>emptyList() : hazards;
        for (ObservedHazard hazard : active) {
            if (hazard == null || !hazard.isActiveAt(now)) continue;
            if (hazard.intensity01 < config.minIntensity01) continue;
            double confidence = confidenceFor(hazard);
            if (confidence < config.minConfidence01) continue;
            WarningAlert existing = findActive(hazard, now);
            WarningAlert.Polygon polygon = polygonFor(hazard, config.polygonPaddingMeters);
            double centerX = (hazard.startX + hazard.endX) * 0.5D;
            double centerZ = (hazard.startZ + hazard.endZ) * 0.5D;
            double radius = clamp(
                Math.max(hazard.radiusMeters, hazard.lengthMeters * 0.5D) + config.polygonPaddingMeters,
                10.0D,
                20000.0D);
            if (existing == null) {
                String key = sourceKey(hazard);
                Double lastIssue = lastIssueTimes.get(key);
                if (lastIssue != null && now - lastIssue.doubleValue() < config.issueCooldownSeconds) continue;
                long id = nextId++;
                WarningAlert issued = new WarningAlert(
                    id,
                    hazard.type,
                    hazard.severity,
                    WarningState.ISSUED,
                    confidence,
                    centerX,
                    centerZ,
                    radius,
                    polygon.x,
                    polygon.z,
                    now,
                    now,
                    now + config.warningDurationSeconds,
                    true,
                    hazard.id,
                    hazard.sourceStormId,
                    hazard.sourceTornadoId,
                    0,
                    summary(hazard, confidence));
                warnings.add(issued);
                lastIssueTimes.put(key, Double.valueOf(now));
                issueCount++;
            } else if (now - existing.updatedAtSeconds >= config.updateCooldownSeconds) {
                WarningAlert updated = new WarningAlert(
                    existing.id,
                    hazard.type,
                    hazard.severity,
                    WarningState.UPDATED,
                    confidence,
                    centerX,
                    centerZ,
                    radius,
                    polygon.x,
                    polygon.z,
                    existing.issuedAtSeconds,
                    now,
                    Math.max(existing.expiresAtSeconds, now + config.warningDurationSeconds),
                    true,
                    hazard.id,
                    hazard.sourceStormId,
                    hazard.sourceTornadoId,
                    existing.transitions + 1,
                    summary(hazard, confidence));
                replace(existing.id, updated);
                updateCount++;
            }
        }
        enforceCap();
    }

    private void expireOld(double now) {
        for (int i = 0; i < warnings.size(); i++) {
            WarningAlert warning = warnings.get(i);
            if (warning.active && now > warning.expiresAtSeconds) {
                warnings.set(
                    i,
                    new WarningAlert(
                        warning.id,
                        warning.type,
                        warning.severity,
                        WarningState.EXPIRED,
                        warning.confidence01,
                        warning.centerX,
                        warning.centerZ,
                        warning.radiusMeters,
                        warning.polygonX,
                        warning.polygonZ,
                        warning.issuedAtSeconds,
                        warning.updatedAtSeconds,
                        warning.expiresAtSeconds,
                        false,
                        warning.sourceHazardId,
                        warning.sourceStormId,
                        warning.sourceTornadoId,
                        warning.transitions,
                        warning.summary));
                expireCount++;
            }
        }
    }

    private WarningAlert findActive(ObservedHazard hazard, double now) {
        for (WarningAlert warning : warnings) {
            if (!warning.isActiveAt(now) || warning.type != hazard.type) continue;
            if (warning.sourceHazardId == hazard.id && hazard.id > 0L) return warning;
            if (hazard.sourceStormId >= 0 && warning.sourceStormId == hazard.sourceStormId
                && hazard.sourceTornadoId == warning.sourceTornadoId) return warning;
        }
        return null;
    }

    private void replace(long id, WarningAlert replacement) {
        for (int i = 0; i < warnings.size(); i++) {
            if (warnings.get(i).id == id) {
                warnings.set(i, replacement);
                return;
            }
        }
    }

    private void enforceCap() {
        while (warnings.size() > config.maxWarnings) {
            int removeIndex = -1;
            for (int i = 0; i < warnings.size(); i++) {
                if (!warnings.get(i).active) {
                    removeIndex = i;
                    break;
                }
            }
            if (removeIndex < 0) removeIndex = 0;
            warnings.remove(removeIndex);
        }
        while (lastIssueTimes.size() > config.maxWarnings * 2) {
            String firstKey = lastIssueTimes.keySet()
                .iterator()
                .next();
            lastIssueTimes.remove(firstKey);
        }
    }

    private static String sourceKey(ObservedHazard hazard) {
        return hazard.type.name() + "|" + hazard.sourceStormId + "|" + hazard.sourceTornadoId;
    }

    private double confidenceFor(ObservedHazard hazard) {
        double severityPart = hazard.severity.ordinal() / 4.0D;
        return ObservedHazard.clamp01(
            config.baseConfidence + config.intensityConfidenceWeight * hazard.intensity01
                + config.severityConfidenceWeight * severityPart);
    }

    private static String summary(ObservedHazard hazard, double confidence) {
        return String.format(
            Locale.ROOT,
            "Observed %s hazard %s; confidence %.2f; hazard id %d.",
            hazard.type.name()
                .toLowerCase(Locale.ROOT),
            hazard.severity.name()
                .toLowerCase(Locale.ROOT),
            confidence,
            hazard.id);
    }

    private static WarningAlert.Polygon polygonFor(ObservedHazard hazard, double padding) {
        double dx = hazard.endX - hazard.startX;
        double dz = hazard.endZ - hazard.startZ;
        double length = Math.hypot(dx, dz);
        double halfWidth = Math.max(10.0D, hazard.radiusMeters + padding);
        if (length <= 1.0E-9D) {
            return new WarningAlert.Polygon(
                new double[] { hazard.centerX - halfWidth, hazard.centerX + halfWidth, hazard.centerX + halfWidth,
                    hazard.centerX - halfWidth },
                new double[] { hazard.centerZ - halfWidth, hazard.centerZ - halfWidth, hazard.centerZ + halfWidth,
                    hazard.centerZ + halfWidth });
        }
        double ux = dx / length;
        double uz = dz / length;
        double nx = -uz * halfWidth;
        double nz = ux * halfWidth;
        double padAlong = Math.min(length * 0.5D, halfWidth);
        double sx = hazard.startX - ux * padAlong;
        double sz = hazard.startZ - uz * padAlong;
        double ex = hazard.endX + ux * padAlong;
        double ez = hazard.endZ + uz * padAlong;
        return new WarningAlert.Polygon(
            new double[] { sx + nx, sx - nx, ex - nx, ex + nx },
            new double[] { sz + nz, sz - nz, ez - nz, ez + nz });
    }

    public List<WarningAlert> warnings() {
        return Collections.unmodifiableList(new ArrayList<WarningAlert>(warnings));
    }

    public List<WarningAlert> activeWarnings(double nowSeconds) {
        double now = ObservedHazard.finiteOrZero(nowSeconds);
        List<WarningAlert> result = new ArrayList<WarningAlert>();
        for (WarningAlert warning : warnings) {
            if (warning.isActiveAt(now)) result.add(warning);
        }
        return Collections.unmodifiableList(result);
    }

    public int activeCount(double nowSeconds) {
        return activeWarnings(nowSeconds).size();
    }

    public Snapshot snapshot() {
        return new Snapshot(timeSeconds, nextId, issueCount, updateCount, expireCount, warnings, lastIssueTimes);
    }

    public void restore(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        if (!Double.isFinite(snapshot.timeSeconds) || snapshot.timeSeconds < 0.0D) {
            throw new IllegalArgumentException("warning snapshot time must be finite and non-negative");
        }
        if (snapshot.nextId < 1L) throw new IllegalArgumentException("warning snapshot nextId must be positive");
        if (snapshot.issueCount < 0 || snapshot.updateCount < 0 || snapshot.expireCount < 0) {
            throw new IllegalArgumentException("warning snapshot counters must be non-negative");
        }
        if (snapshot.warnings == null || snapshot.lastIssueTimes == null) {
            throw new IllegalArgumentException("warning snapshot collections must not be null");
        }
        if (snapshot.warnings.size() > config.maxWarnings * 4) {
            throw new IllegalArgumentException("warning snapshot exceeds bounded capacity");
        }
        List<WarningAlert> validatedWarnings = new ArrayList<WarningAlert>();
        for (WarningAlert warning : snapshot.warnings) {
            if (warning == null) throw new IllegalArgumentException("warning snapshot contains null");
            if (!Double.isFinite(warning.centerX) || !Double.isFinite(warning.centerZ)
                || !Double.isFinite(warning.radiusMeters)
                || !Double.isFinite(warning.confidence01)
                || !Double.isFinite(warning.issuedAtSeconds)
                || !Double.isFinite(warning.updatedAtSeconds)
                || !Double.isFinite(warning.expiresAtSeconds)) {
                throw new IllegalArgumentException("warning snapshot contains non-finite state");
            }
            validatedWarnings.add(
                new WarningAlert(
                    warning.id,
                    warning.type,
                    warning.severity,
                    warning.state,
                    warning.confidence01,
                    warning.centerX,
                    warning.centerZ,
                    warning.radiusMeters,
                    warning.polygonX,
                    warning.polygonZ,
                    warning.issuedAtSeconds,
                    warning.updatedAtSeconds,
                    warning.expiresAtSeconds,
                    warning.active,
                    warning.sourceHazardId,
                    warning.sourceStormId,
                    warning.sourceTornadoId,
                    warning.transitions,
                    warning.summary));
        }
        while (validatedWarnings.size() > config.maxWarnings) validatedWarnings.remove(0);
        Map<String, Double> validatedIssueTimes = new LinkedHashMap<String, Double>();
        for (Map.Entry<String, Double> entry : snapshot.lastIssueTimes.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null
                || !Double.isFinite(
                    entry.getValue()
                        .doubleValue())
                || entry.getValue()
                    .doubleValue() < 0.0D) {
                throw new IllegalArgumentException("warning snapshot contains invalid cooldown state");
            }
            validatedIssueTimes.put(entry.getKey(), entry.getValue());
        }
        warnings.clear();
        warnings.addAll(validatedWarnings);
        lastIssueTimes.clear();
        lastIssueTimes.putAll(validatedIssueTimes);
        this.timeSeconds = snapshot.timeSeconds;
        this.nextId = snapshot.nextId;
        this.issueCount = snapshot.issueCount;
        this.updateCount = snapshot.updateCount;
        this.expireCount = snapshot.expireCount;
    }

    private static double clamp(double value, double min, double max) {
        if (!(value > min)) return min;
        if (value > max) return max;
        return value;
    }

    public static final class Snapshot {

        public final double timeSeconds;
        public final long nextId;
        public final int issueCount;
        public final int updateCount;
        public final int expireCount;
        public final List<WarningAlert> warnings;
        public final Map<String, Double> lastIssueTimes;

        public Snapshot(double timeSeconds, long nextId, int issueCount, int updateCount, int expireCount,
            List<WarningAlert> warnings, Map<String, Double> lastIssueTimes) {
            this.timeSeconds = timeSeconds;
            this.nextId = nextId;
            this.issueCount = issueCount;
            this.updateCount = updateCount;
            this.expireCount = expireCount;
            this.warnings = warnings == null ? null
                : Collections.unmodifiableList(new ArrayList<WarningAlert>(warnings));
            this.lastIssueTimes = lastIssueTimes == null ? null
                : Collections.unmodifiableMap(new LinkedHashMap<String, Double>(lastIssueTimes));
        }
    }
}
