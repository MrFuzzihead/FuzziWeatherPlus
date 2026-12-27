package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.TornadoTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.TornadoTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;

/**
 * Pure deterministic observer of current/observed hazards. It derives footprints from existing storm/tornado/lightning
 * state and optional grid microphysics summaries; it never forecasts future tornadoes or invents hazards from paused
 * or offscreen objects.
 */
public final class HazardMonitor {

    private final HazardConfig config;
    private final List<ObservedHazard> hazards = new ArrayList<ObservedHazard>();
    private long nextId = 1L;
    private double timeSeconds;

    public HazardMonitor(HazardConfig config) {
        if (config == null) throw new IllegalArgumentException("config");
        this.config = config;
    }

    public HazardConfig config() {
        return config;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    /**
     * Advances observed hazards to {@code nowSeconds}. Offscreen/paused storms and tornados are ignored (and do not
     * refresh or create hazards). Existing hazards expire by their bounded duration.
     */
    public void update(double nowSeconds, List<Storm> storms, List<Tornado> tornados, List<LightningStrike> strikes,
        double gridReflectivityDbz, double gridRainRate01, double gridHailProxy01) {
        if (!config.enabled) return;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        this.timeSeconds = now;
        expireOld(now);

        List<Storm> safeStorms = storms == null ? Collections.<Storm>emptyList() : storms;
        Map<Long, Storm> stormsById = new HashMap<Long, Storm>();
        for (Storm storm : safeStorms) {
            if (storm != null) stormsById.put(Long.valueOf(storm.id()), storm);
        }

        // Tornado tracks/swaths: observed only while the tornado and parent are simulated/active.
        if (tornados != null) {
            for (Tornado tornado : tornados) {
                if (tornado == null || tornado.finished()) continue;
                Storm parent = stormsById.get(Long.valueOf(tornado.parentStormId()));
                TornadoTrack track = TornadoTrackFactory.fromTornado(tornado, parent);
                if (track == null || !track.simulated()) continue;
                if (track.peakWindMps < config.tornadoMinPeakWindMps) continue;
                double radius = clamp(track.radiusMeters * config.tornadoRadiusScale, 10.0D, config.maxRadiusMeters);
                double heading = ForecastEngine.bearingDegrees(track.velocityXMps, track.velocityZMps);
                HazardSeverity severity = severityForTornadoWind(track.peakWindMps);
                double intensity = clamp01(track.peakWindMps / 100.0D);
                upsert(
                    HazardType.TORNADO,
                    track.parentStormId,
                    track.id,
                    track.x,
                    track.z,
                    track.x,
                    track.z,
                    radius,
                    heading,
                    intensity,
                    severity,
                    now,
                    config.tornadoDurationSeconds,
                    true);
            }
        }

        for (Storm storm : safeStorms) {
            if (storm == null || !storm.active() || !storm.simulated()) continue;
            double heading = ForecastEngine.bearingDegrees(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
            double dirX = Math.sin(Math.toRadians(heading));
            double dirZ = Math.cos(Math.toRadians(heading));
            double radius = clamp(storm.radiusMeters(), 10.0D, config.maxRadiusMeters);

            // Downburst/straight-line wind swath derived from existing storm downdraft/wind-swath proxies.
            double downdraft = clamp01(storm.downdraft01());
            double peakWind = Math.max(
                storm.windSwathPeakMps(),
                Math.max(Math.hypot(storm.windXMps(), storm.windZMps()) * downdraft, 30.0D * downdraft));
            if (downdraft >= config.downburstMinDowndraft01 && peakWind >= config.downburstMinWindMps) {
                double length = clamp(
                    Math.max(radius * config.downburstLengthFactor, peakWind * 4.0D),
                    0.0D,
                    config.maxLengthMeters);
                double half = length * 0.5D;
                double width = clamp(radius * config.downburstWidthFactor, 10.0D, config.maxRadiusMeters);
                upsert(
                    HazardType.DOWNBURST_WIND,
                    storm.id(),
                    -1L,
                    storm.x() - dirX * half,
                    storm.z() - dirZ * half,
                    storm.x() + dirX * half,
                    storm.z() + dirZ * half,
                    width,
                    heading,
                    clamp01(peakWind / 50.0D),
                    severityForWind(peakWind),
                    now,
                    config.downburstDurationSeconds,
                    true);
            }

            // Hail swath from storm hail proxy (optionally boosted by grid graupel/hail proxy).
            double hail = Math.max(
                clamp01(storm.hailIntensity()),
                Math.min(clamp01(gridHailProxy01), clamp01(storm.precipitationRate01())));
            if (hail >= config.hailMinIntensity01) {
                double length = clamp(radius * config.hailLengthFactor, 0.0D, config.maxLengthMeters);
                double half = length * 0.5D;
                double width = clamp(radius * config.hailWidthFactor, 10.0D, config.maxRadiusMeters);
                upsert(
                    HazardType.HAIL,
                    storm.id(),
                    -1L,
                    storm.x() - dirX * half,
                    storm.z() - dirZ * half,
                    storm.x() + dirX * half,
                    storm.z() + dirZ * half,
                    width,
                    heading,
                    hail,
                    severityForHail(hail),
                    now,
                    config.hailDurationSeconds,
                    true);
            }

            // Active electrification is a current observed lightning-risk footprint for the whole storm radius;
            // it stays present between individual flashes while the storm remains electrically active.
            if (storm.isElectrified()) {
                double lightningRiskRadius = clamp(
                    Math.max(config.lightningRadiusMeters, radius),
                    50.0D,
                    config.maxRadiusMeters);
                double charge = clamp01(storm.electrificationCharge01());
                upsert(
                    HazardType.LIGHTNING_RISK,
                    storm.id(),
                    -1L,
                    storm.x(),
                    storm.z(),
                    storm.x(),
                    storm.z(),
                    lightningRiskRadius,
                    heading,
                    charge,
                    severityForLightning(charge),
                    now,
                    config.lightningDurationSeconds,
                    false);
            }

            // Heavy rain/flash-flood index from current storm precipitation and optional grid surface rain rate.
            double rain = Math.max(clamp01(storm.precipitationRate01()), clamp01(gridRainRate01));
            if (rain >= config.floodMinRainRate01) {
                double floodRadius = clamp(radius * config.floodRadiusFactor, 10.0D, config.maxRadiusMeters);
                upsert(
                    HazardType.HEAVY_RAIN_FLASH_FLOOD,
                    storm.id(),
                    -1L,
                    storm.x(),
                    storm.z(),
                    storm.x(),
                    storm.z(),
                    floodRadius,
                    heading,
                    rain,
                    severityForRain(rain),
                    now,
                    config.floodDurationSeconds,
                    false);
            }
        }

        // Observed lightning strikes create/refresh a bounded lightning-risk area around the latest strike.
        if (strikes != null) {
            for (LightningStrike strike : strikes) {
                if (strike == null) continue;
                if (now - strike.timeSeconds > config.lightningDurationSeconds) continue;
                if (strike.timeSeconds < 0.0D || strike.timeSeconds > now + 1.0E-9D) continue;
                Storm strikeStorm = stormsById.get(Long.valueOf(strike.stormId));
                if (strikeStorm != null && (!strikeStorm.active() || !strikeStorm.simulated())) continue;
                if (strikeStorm != null && strikeStorm.isElectrified()) continue;
                double radius = clamp(config.lightningRadiusMeters, 50.0D, config.maxRadiusMeters);
                upsert(
                    HazardType.LIGHTNING_RISK,
                    strike.stormId,
                    -1L,
                    strike.x,
                    strike.z,
                    strike.x,
                    strike.z,
                    radius,
                    0.0D,
                    clamp01(strike.power),
                    severityForLightning(strike.power),
                    now,
                    config.lightningDurationSeconds,
                    false);
            }
        }
        enforceCap();
    }

    private void expireOld(double now) {
        for (int i = 0; i < hazards.size(); i++) {
            ObservedHazard hazard = hazards.get(i);
            if (hazard.active && now > hazard.expiresAtSeconds) {
                hazards.set(i, hazard.withActive(false));
            }
        }
    }

    private void upsert(HazardType type, long stormId, long tornadoId, double startX, double startZ, double endX,
        double endZ, double radiusMeters, double heading, double intensity, HazardSeverity severity, double now,
        double duration, boolean preserveStart) {
        ObservedHazard existing = null;
        for (ObservedHazard hazard : hazards) {
            if (!hazard.active || hazard.type != type
                || hazard.sourceStormId != stormId
                || hazard.sourceTornadoId != tornadoId) continue;
            existing = hazard;
            break;
        }
        double safeStartX = existing != null && preserveStart ? existing.startX : startX;
        double safeStartZ = existing != null && preserveStart ? existing.startZ : startZ;
        double length = Math.hypot(endX - safeStartX, endZ - safeStartZ);
        double centerX = (safeStartX + endX) * 0.5D;
        double centerZ = (safeStartZ + endZ) * 0.5D;
        double safeRadius = clamp(radiusMeters, 10.0D, config.maxRadiusMeters);
        long id = existing == null ? nextId++ : existing.id;
        double observedAt = existing == null ? now : existing.observedAtSeconds;
        if (length > config.maxLengthMeters) {
            double scale = config.maxLengthMeters / length;
            endX = safeStartX + (endX - safeStartX) * scale;
            endZ = safeStartZ + (endZ - safeStartZ) * scale;
            length = config.maxLengthMeters;
            centerX = (safeStartX + endX) * 0.5D;
            centerZ = (safeStartZ + endZ) * 0.5D;
        }
        ObservedHazard updated = new ObservedHazard(
            id,
            type,
            severity,
            intensity,
            centerX,
            centerZ,
            safeStartX,
            safeStartZ,
            endX,
            endZ,
            safeRadius,
            length,
            heading,
            observedAt,
            now,
            now + duration,
            true,
            stormId,
            tornadoId);
        if (existing == null) {
            hazards.add(updated);
        } else {
            for (int i = 0; i < hazards.size(); i++) {
                if (hazards.get(i).id == existing.id) {
                    hazards.set(i, updated);
                    break;
                }
            }
        }
    }

    private void enforceCap() {
        while (hazards.size() > config.maxHazards) {
            int removeIndex = -1;
            for (int i = 0; i < hazards.size(); i++) {
                if (!hazards.get(i).active) {
                    removeIndex = i;
                    break;
                }
            }
            if (removeIndex < 0) removeIndex = 0;
            hazards.remove(removeIndex);
        }
    }

    public List<ObservedHazard> hazards() {
        return Collections.unmodifiableList(new ArrayList<ObservedHazard>(hazards));
    }

    public List<ObservedHazard> activeHazards(double nowSeconds) {
        double now = ObservedHazard.finiteOrZero(nowSeconds);
        List<ObservedHazard> result = new ArrayList<ObservedHazard>();
        for (ObservedHazard hazard : hazards) {
            if (hazard.isActiveAt(now)) result.add(hazard);
        }
        return Collections.unmodifiableList(result);
    }

    public int activeCount(double nowSeconds) {
        return activeHazards(nowSeconds).size();
    }

    public int countByType(HazardType type, boolean activeOnly, double nowSeconds) {
        int count = 0;
        for (ObservedHazard hazard : hazards) {
            if (type != null && hazard.type != type) continue;
            if (activeOnly && !hazard.isActiveAt(nowSeconds)) continue;
            count++;
        }
        return count;
    }

    public Snapshot snapshot() {
        return new Snapshot(timeSeconds, nextId, hazards);
    }

    public void restore(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        if (!Double.isFinite(snapshot.timeSeconds) || snapshot.timeSeconds < 0.0D) {
            throw new IllegalArgumentException("hazard snapshot time must be finite and non-negative");
        }
        if (snapshot.nextId < 1L) throw new IllegalArgumentException("hazard snapshot nextId must be positive");
        if (snapshot.hazards == null) throw new IllegalArgumentException("hazard snapshot hazards must not be null");
        if (snapshot.hazards.size() > config.maxHazards * 4) {
            throw new IllegalArgumentException("hazard snapshot exceeds bounded capacity");
        }
        List<ObservedHazard> validatedHazards = new ArrayList<ObservedHazard>();
        for (ObservedHazard hazard : snapshot.hazards) {
            if (hazard == null) throw new IllegalArgumentException("hazard snapshot contains null");
            if (!Double.isFinite(hazard.centerX) || !Double.isFinite(hazard.centerZ)
                || !Double.isFinite(hazard.startX)
                || !Double.isFinite(hazard.startZ)
                || !Double.isFinite(hazard.endX)
                || !Double.isFinite(hazard.endZ)
                || !Double.isFinite(hazard.radiusMeters)
                || !Double.isFinite(hazard.lengthMeters)
                || !Double.isFinite(hazard.observedAtSeconds)
                || !Double.isFinite(hazard.lastObservedAtSeconds)
                || !Double.isFinite(hazard.expiresAtSeconds)
                || !Double.isFinite(hazard.intensity01)) {
                throw new IllegalArgumentException("hazard snapshot contains non-finite state");
            }
            validatedHazards.add(
                new ObservedHazard(
                    hazard.id,
                    hazard.type,
                    hazard.severity,
                    hazard.intensity01,
                    hazard.centerX,
                    hazard.centerZ,
                    hazard.startX,
                    hazard.startZ,
                    hazard.endX,
                    hazard.endZ,
                    hazard.radiusMeters,
                    hazard.lengthMeters,
                    hazard.headingDegrees,
                    hazard.observedAtSeconds,
                    hazard.lastObservedAtSeconds,
                    hazard.expiresAtSeconds,
                    hazard.active,
                    hazard.sourceStormId,
                    hazard.sourceTornadoId));
        }
        while (validatedHazards.size() > config.maxHazards) validatedHazards.remove(0);
        hazards.clear();
        hazards.addAll(validatedHazards);
        this.timeSeconds = snapshot.timeSeconds;
        this.nextId = snapshot.nextId;
    }

    private static HazardSeverity severityForTornadoWind(double windMps) {
        if (windMps >= 89.0D) return HazardSeverity.EXTREME;
        if (windMps >= 60.0D) return HazardSeverity.SEVERE;
        if (windMps >= 38.0D) return HazardSeverity.MODERATE;
        return HazardSeverity.MINOR;
    }

    private static HazardSeverity severityForWind(double windMps) {
        if (windMps >= 40.0D) return HazardSeverity.EXTREME;
        if (windMps >= 30.0D) return HazardSeverity.SEVERE;
        if (windMps >= 22.0D) return HazardSeverity.MODERATE;
        return HazardSeverity.MINOR;
    }

    private static HazardSeverity severityForHail(double hail01) {
        if (hail01 >= 0.75D) return HazardSeverity.EXTREME;
        if (hail01 >= 0.5D) return HazardSeverity.SEVERE;
        if (hail01 >= 0.3D) return HazardSeverity.MODERATE;
        return HazardSeverity.MINOR;
    }

    private static HazardSeverity severityForRain(double rain01) {
        if (rain01 >= 0.8D) return HazardSeverity.EXTREME;
        if (rain01 >= 0.6D) return HazardSeverity.SEVERE;
        if (rain01 >= 0.45D) return HazardSeverity.MODERATE;
        return HazardSeverity.MINOR;
    }

    private static HazardSeverity severityForLightning(double power) {
        if (power >= 0.75D) return HazardSeverity.SEVERE;
        if (power >= 0.5D) return HazardSeverity.MODERATE;
        if (power > 0.0D) return HazardSeverity.MINOR;
        return HazardSeverity.NONE;
    }

    private static double clamp(double value, double min, double max) {
        if (!(value > min)) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    public static final class Snapshot {

        public final double timeSeconds;
        public final long nextId;
        public final List<ObservedHazard> hazards;

        public Snapshot(double timeSeconds, long nextId, List<ObservedHazard> hazards) {
            this.timeSeconds = timeSeconds;
            this.nextId = nextId;
            this.hazards = hazards == null ? null
                : Collections.unmodifiableList(new ArrayList<ObservedHazard>(hazards));
        }
    }
}
