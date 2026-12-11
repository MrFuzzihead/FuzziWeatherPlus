package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Strongest cold-pool influence wins at a point. */
public final class ColdPoolField implements AirMassSource {

    private final List<ColdPool> pools = new ArrayList<ColdPool>();

    public void add(ColdPool pool) {
        if (pool != null) pools.add(pool);
    }

    public void clear() {
        pools.clear();
    }

    public List<ColdPool> pools() {
        return Collections.unmodifiableList(pools);
    }

    public ColdPool get(long stormId) {
        for (ColdPool pool : pools) {
            if (pool.stormId() == stormId) return pool;
        }
        return null;
    }

    public void remove(long stormId) {
        for (int i = pools.size() - 1; i >= 0; i--) {
            if (pools.get(i)
                .stormId() == stormId) pools.remove(i);
        }
    }

    public void advance(double seconds) {
        for (ColdPool pool : pools) pool.advance(seconds);
    }

    @Override
    public AirMassSample sample(double x, double z, double timeSeconds) {
        ColdPool strongest = strongestAt(x, z, -1L);
        return strongest == null ? AirMassSample.NONE : strongest.sample(x, z);
    }

    /** Strongest pool influence at a point, ignoring one storm's own pool. */
    public double influenceAt(double x, double z, long ignoredStormId) {
        ColdPool strongest = strongestAt(x, z, ignoredStormId);
        return strongest == null ? 0.0D : strongest.influenceAt(x, z);
    }

    private ColdPool strongestAt(double x, double z, long ignoredStormId) {
        ColdPool strongest = null;
        double influence = 0.0D;
        for (ColdPool pool : pools) {
            if (pool.stormId() == ignoredStormId) continue;
            double candidate = pool.influenceAt(x, z);
            if (candidate > influence || (candidate == influence && strongest != null
                && pool.temperatureOffsetCelsius() < strongest.temperatureOffsetCelsius())) {
                influence = candidate;
                strongest = pool;
            }
        }
        return strongest;
    }
}
