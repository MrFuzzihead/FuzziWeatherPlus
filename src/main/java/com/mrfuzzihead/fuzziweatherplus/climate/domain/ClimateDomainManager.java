package com.mrfuzzihead.fuzziweatherplus.climate.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;

/**
 * Pure-core bounded multi-dimension climate-domain manager for M6.3f. Supports lazy domain/region activation, bounded
 * inverse-distance blending of active regions, analytic edge fallback outside active regions, bounded LRU domain
 * eviction, multi-dimension routing by ClimateDomainId and deterministic snapshots for optional persistence.
 */
public final class ClimateDomainManager {

    public interface ClimateSource {

        ClimateSample sample(double x, double z, double timeSeconds);
    }

    private final ClimateDomainConfig config;
    private final Map<ClimateDomainId, Domain> domains = new LinkedHashMap<ClimateDomainId, Domain>();
    private long useCounter;
    private long sampleCount;
    private long fallbackCount;
    private long blendedCount;
    private long lazyActivationCount;
    private long evictedDomainCount;

    public ClimateDomainManager(ClimateDomainConfig config) {
        this.config = config == null ? ClimateDomainConfig.defaults() : config;
    }

    public ClimateDomainConfig config() {
        return config;
    }

    public long sampleCount() {
        return sampleCount;
    }

    public long fallbackCount() {
        return fallbackCount;
    }

    public long blendedCount() {
        return blendedCount;
    }

    public long lazyActivationCount() {
        return lazyActivationCount;
    }

    public long evictedDomainCount() {
        return evictedDomainCount;
    }

    public int domainCount() {
        return domains.size();
    }

    public synchronized void registerDomain(ClimateDomainId id, ClimateSource analyticEdgeSource) {
        if (id == null) throw new IllegalArgumentException("id");
        if (!domains.containsKey(id)) {
            if (domains.size() >= config.maxDomains) evictOldest();
            domains.put(id, new Domain(id, analyticEdgeSource));
        }
    }

    public synchronized void addRegion(ClimateDomainId domainId, long regionId, double x, double z, double radiusMeters,
        ClimateSource source, boolean active) {
        Domain domain = domains.get(domainId);
        if (domain == null) throw new IllegalArgumentException("unknown climate domain: " + domainId);
        Region region = new Region(regionId, x, z, Math.max(1.0D, radiusMeters), source, active);
        domain.regions.put(Long.valueOf(regionId), region);
        if (active) enforceActiveRegionCap(domain);
    }

    public synchronized int activeRegionCount(ClimateDomainId id) {
        Domain d = domains.get(id);
        if (d == null) return 0;
        int count = 0;
        for (Region r : d.regions.values()) if (r.active) count++;
        return count;
    }

    public synchronized void activateRegionsAround(ClimateDomainId domainId, double x, double z, double timeSeconds) {
        Domain domain = domains.get(domainId);
        if (domain == null) return;
        domain.lastUsed = ++useCounter;
        boolean changed = false;
        for (Region region : domain.regions.values()) {
            if (region.active) continue;
            double distance = Math.hypot(region.x - x, region.z - z);
            if (distance <= region.radiusMeters + config.blendDistanceMeters) {
                region.active = true;
                region.lastUsed = ++useCounter;
                lazyActivationCount++;
                changed = true;
            }
        }
        if (changed) enforceActiveRegionCap(domain);
    }

    public synchronized ClimateSample sample(ClimateDomainId domainId, double x, double z, double timeSeconds) {
        sampleCount++;
        Domain domain = domains.get(domainId);
        if (domain == null) {
            fallbackCount++;
            return analyticFallback(x, z, timeSeconds);
        }
        domain.lastUsed = ++useCounter;
        List<Region> active = new ArrayList<Region>();
        for (Region region : domain.regions.values()) {
            if (!region.active) continue;
            double distance = Math.hypot(region.x - x, region.z - z);
            if (distance <= region.radiusMeters + config.blendDistanceMeters) active.add(region);
        }
        if (active.isEmpty()) {
            fallbackCount++;
            return domain.edgeSource == null ? analyticFallback(x, z, timeSeconds)
                : domain.edgeSource.sample(x, z, timeSeconds);
        }
        if (active.size() == 1) {
            Region region = active.get(0);
            region.lastUsed = ++useCounter;
            if (region.source == null) {
                fallbackCount++;
                return analyticFallback(x, z, timeSeconds);
            }
            return region.source.sample(x, z, timeSeconds);
        }
        Collections.sort(active, new Comparator<Region>() {

            @Override
            public int compare(Region a, Region b) {
                double da = Math.hypot(a.x - x, a.z - z);
                double db = Math.hypot(b.x - x, b.z - z);
                int cmp = Double.compare(da, db);
                return cmp != 0 ? cmp : Long.compare(a.id, b.id);
            }
        });
        int limit = Math.min(active.size(), Math.min(4, config.maxActiveRegions));
        double sumTemp = 0.0D;
        double sumNorm = 0.0D;
        double sumHum = 0.0D;
        double sumElev = 0.0D;
        double sumDew = 0.0D;
        double sumPressure = 0.0D;
        double sumWindX = 0.0D;
        double sumWindZ = 0.0D;
        double sumVapour = 0.0D;
        double sumMix = 0.0D;
        double sumLift = 0.0D;
        double weightSum = 0.0D;
        for (int i = 0; i < limit; i++) {
            Region region = active.get(i);
            if (region.source == null) continue;
            ClimateSample sample = region.source.sample(x, z, timeSeconds);
            if (sample == null) continue;
            double d = Math.max(1.0D, Math.hypot(region.x - x, region.z - z) - region.radiusMeters);
            double weight = 1.0D / (d + 1.0D);
            weightSum += weight;
            sumTemp += sample.temperatureCelsius * weight;
            sumNorm += sample.normalizedTemperature * weight;
            sumHum += sample.relativeHumidity * weight;
            sumElev += sample.elevationMeters * weight;
            sumDew += sample.dewPointCelsius * weight;
            sumPressure += sample.pressureHpa * weight;
            sumWindX += sample.windXMps * weight;
            sumWindZ += sample.windZMps * weight;
            sumVapour += sample.vapourPressureHpa * weight;
            sumMix += sample.mixingRatioGPerKg * weight;
            sumLift += sample.lift01 * weight;
            region.lastUsed = ++useCounter;
        }
        if (!(weightSum > 0.0D)) {
            fallbackCount++;
            return domain.edgeSource == null ? analyticFallback(x, z, timeSeconds)
                : domain.edgeSource.sample(x, z, timeSeconds);
        }
        blendedCount++;
        return new ClimateSample(
            sumTemp / weightSum,
            sumNorm / weightSum,
            sumHum / weightSum,
            sumElev / weightSum,
            sumDew / weightSum,
            sumPressure / weightSum,
            sumWindX / weightSum,
            sumWindZ / weightSum,
            sumVapour / weightSum,
            sumMix / weightSum,
            sumLift / weightSum);
    }

    /** Analytic edge fallback without activating or blending regions (used by chunk/border/budget fallbacks). */
    public synchronized ClimateSample edgeSample(ClimateDomainId domainId, double x, double z, double timeSeconds) {
        fallbackCount++;
        Domain domain = domains.get(domainId);
        if (domain == null || domain.edgeSource == null) return analyticFallback(x, z, timeSeconds);
        return domain.edgeSource.sample(x, z, timeSeconds);
    }

    private void enforceActiveRegionCap(Domain domain) {
        List<Region> active = new ArrayList<Region>();
        for (Region r : domain.regions.values()) if (r.active) active.add(r);
        while (active.size() > config.maxActiveRegions) {
            Region oldest = null;
            for (Region r : active) if (oldest == null || r.lastUsed < oldest.lastUsed) oldest = r;
            if (oldest == null) break;
            oldest.active = false;
            active.remove(oldest);
        }
    }

    private void evictOldest() {
        Domain oldest = null;
        for (Domain d : domains.values()) if (oldest == null || d.lastUsed < oldest.lastUsed) oldest = d;
        if (oldest != null) {
            domains.remove(oldest.id);
            evictedDomainCount++;
        }
    }

    private static ClimateSample analyticFallback(double x, double z, double timeSeconds) {
        return new ClimateSample(15.0D, 0.5D, 0.5D, 64.0D, 0.0D, 1013.25D, 0.0D, 0.0D);
    }

    public synchronized Snapshot snapshot() {
        List<DomainSnapshot> domainSnapshots = new ArrayList<DomainSnapshot>();
        for (Domain d : domains.values()) {
            List<RegionSnapshot> regions = new ArrayList<RegionSnapshot>();
            for (Region r : d.regions.values()) {
                regions.add(new RegionSnapshot(r.id, r.x, r.z, r.radiusMeters, r.active, r.lastUsed));
            }
            domainSnapshots.add(new DomainSnapshot(d.id, d.lastUsed, regions));
        }
        return new Snapshot(
            config,
            useCounter,
            sampleCount,
            fallbackCount,
            blendedCount,
            lazyActivationCount,
            evictedDomainCount,
            domainSnapshots);
    }

    public synchronized void restore(Snapshot snapshot, Map<ClimateDomainId, ClimateSource> edgeSources,
        Map<Long, ClimateSource> regionSources) {
        domains.clear();
        if (snapshot == null) {
            useCounter = sampleCount = fallbackCount = blendedCount = lazyActivationCount = evictedDomainCount = 0L;
            return;
        }
        useCounter = snapshot.useCounter;
        sampleCount = snapshot.sampleCount;
        fallbackCount = snapshot.fallbackCount;
        blendedCount = snapshot.blendedCount;
        lazyActivationCount = snapshot.lazyActivationCount;
        evictedDomainCount = snapshot.evictedDomainCount;
        if (snapshot.domains == null) return;
        for (DomainSnapshot ds : snapshot.domains) {
            if (ds == null || ds.id == null || domains.size() >= config.maxDomains) continue;
            ClimateSource edge = edgeSources == null ? null : edgeSources.get(ds.id);
            Domain d = new Domain(ds.id, edge);
            d.lastUsed = ds.lastUsed;
            if (ds.regions != null) {
                for (RegionSnapshot rs : ds.regions) {
                    if (rs == null || d.regions.size() >= 128) continue;
                    ClimateSource src = regionSources == null ? null : regionSources.get(Long.valueOf(rs.id));
                    d.regions.put(
                        Long.valueOf(rs.id),
                        new Region(rs.id, rs.x, rs.z, Math.max(1.0D, rs.radiusMeters), src, rs.active));
                }
                enforceActiveRegionCap(d);
            }
            domains.put(ds.id, d);
        }
    }

    private static final class Domain {

        final ClimateDomainId id;
        final ClimateSource edgeSource;
        final Map<Long, Region> regions = new LinkedHashMap<Long, Region>();
        long lastUsed;

        Domain(ClimateDomainId id, ClimateSource edgeSource) {
            this.id = id;
            this.edgeSource = edgeSource;
        }
    }

    private static final class Region {

        final long id;
        final double x;
        final double z;
        final double radiusMeters;
        final ClimateSource source;
        boolean active;
        long lastUsed;

        Region(long id, double x, double z, double radiusMeters, ClimateSource source, boolean active) {
            this.id = id;
            this.x = Double.isFinite(x) ? x : 0.0D;
            this.z = Double.isFinite(z) ? z : 0.0D;
            this.radiusMeters = Double.isFinite(radiusMeters) ? Math.max(1.0D, radiusMeters) : 1.0D;
            this.source = source;
            this.active = active;
        }
    }

    public static final class Snapshot {

        public final ClimateDomainConfig config;
        public final long useCounter;
        public final long sampleCount;
        public final long fallbackCount;
        public final long blendedCount;
        public final long lazyActivationCount;
        public final long evictedDomainCount;
        public final List<DomainSnapshot> domains;

        public Snapshot(ClimateDomainConfig config, long useCounter, long sampleCount, long fallbackCount,
            long blendedCount, long lazyActivationCount, long evictedDomainCount, List<DomainSnapshot> domains) {
            this.config = config;
            this.useCounter = useCounter;
            this.sampleCount = sampleCount;
            this.fallbackCount = fallbackCount;
            this.blendedCount = blendedCount;
            this.lazyActivationCount = lazyActivationCount;
            this.evictedDomainCount = evictedDomainCount;
            this.domains = domains == null ? Collections.<DomainSnapshot>emptyList()
                : Collections.unmodifiableList(new ArrayList<DomainSnapshot>(domains));
        }
    }

    public static final class DomainSnapshot {

        public final ClimateDomainId id;
        public final long lastUsed;
        public final List<RegionSnapshot> regions;

        public DomainSnapshot(ClimateDomainId id, long lastUsed, List<RegionSnapshot> regions) {
            this.id = id;
            this.lastUsed = lastUsed;
            this.regions = regions == null ? Collections.<RegionSnapshot>emptyList()
                : Collections.unmodifiableList(new ArrayList<RegionSnapshot>(regions));
        }
    }

    public static final class RegionSnapshot {

        public final long id;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final boolean active;
        public final long lastUsed;

        public RegionSnapshot(long id, double x, double z, double radiusMeters, boolean active, long lastUsed) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.active = active;
            this.lastUsed = lastUsed;
        }
    }
}
