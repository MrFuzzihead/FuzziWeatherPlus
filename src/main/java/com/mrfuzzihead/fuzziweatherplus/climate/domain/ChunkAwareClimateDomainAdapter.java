package com.mrfuzzihead.fuzziweatherplus.climate.domain;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;

/**
 * Pure chunk-aware, world-border-aware and sampling-budget-bounded adapter over ClimateDomainManager for M6.3f.
 * The Minecraft world adapter implements ChunkQuery; tests use deterministic fakes. When disabled, callers keep the
 * legacy local fixed-grid/analytic-edge seam and should not call this adapter.
 */
public final class ChunkAwareClimateDomainAdapter {

    public interface ChunkQuery {

        int dimensionId();

        boolean isChunkLoaded(int chunkX, int chunkZ);

        boolean isInsideWorldBorder(double x, double z);
    }

    private final ClimateDomainConfig config;
    private final ClimateDomainManager manager;
    private final ClimateDomainId domainId;
    private final ChunkQuery query;
    private int budgetRemaining;
    private long samples;
    private long borderFallbacks;
    private long unloadedFallbacks;
    private long budgetFallbacks;
    private long chunkQueries;

    public ChunkAwareClimateDomainAdapter(ClimateDomainConfig config, ClimateDomainManager manager,
        ClimateDomainId domainId, ChunkQuery query) {
        if (manager == null) throw new IllegalArgumentException("manager");
        if (domainId == null) throw new IllegalArgumentException("domainId");
        if (query == null) throw new IllegalArgumentException("query");
        this.config = config == null ? ClimateDomainConfig.defaults() : config;
        this.manager = manager;
        this.domainId = domainId;
        this.query = query;
        this.budgetRemaining = this.config.maxChunkSamplesPerStep;
    }

    public synchronized void beginStep() {
        budgetRemaining = config.maxChunkSamplesPerStep;
    }

    public synchronized ClimateSample sample(double x, double z, double timeSeconds) {
        samples++;
        if (!query.isInsideWorldBorder(x, z)) {
            borderFallbacks++;
            return fallbackEdge(x, z, timeSeconds);
        }
        chunkQueries++;
        if (!query.isChunkLoaded((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) {
            unloadedFallbacks++;
            return fallbackEdge(x, z, timeSeconds);
        }
        if (budgetRemaining <= 0) {
            budgetFallbacks++;
            return fallbackEdge(x, z, timeSeconds);
        }
        budgetRemaining--;
        manager.activateRegionsAround(domainId, x, z, timeSeconds);
        return manager.sample(domainId, x, z, timeSeconds);
    }

    private ClimateSample fallbackEdge(double x, double z, double timeSeconds) {
        return manager.edgeSample(domainId, x, z, timeSeconds);
    }

    public ClimateDomainConfig config() {
        return config;
    }

    public ClimateDomainManager manager() {
        return manager;
    }

    public ClimateDomainId domainId() {
        return domainId;
    }

    public int dimensionId() {
        return query.dimensionId();
    }

    public synchronized long samples() {
        return samples;
    }

    public synchronized long borderFallbacks() {
        return borderFallbacks;
    }

    public synchronized long unloadedFallbacks() {
        return unloadedFallbacks;
    }

    public synchronized long budgetFallbacks() {
        return budgetFallbacks;
    }

    public synchronized long chunkQueries() {
        return chunkQueries;
    }

    public synchronized int budgetRemaining() {
        return budgetRemaining;
    }

    public synchronized String summary() {
        return "domains dim=" + query.dimensionId()
            + " loaded="
            + manager.domainCount()
            + " activeRegions="
            + manager.activeRegionCount(domainId)
            + " samples="
            + samples
            + " fallbacks(border/unloaded/budget)="
            + borderFallbacks
            + "/"
            + unloadedFallbacks
            + "/"
            + budgetFallbacks
            + " blended="
            + manager.blendedCount()
            + " lazy="
            + manager.lazyActivationCount();
    }
}
