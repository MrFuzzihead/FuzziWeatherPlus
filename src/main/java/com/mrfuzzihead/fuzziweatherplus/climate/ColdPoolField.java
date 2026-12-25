package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Strongest cold-pool influence wins at a point. */
public final class ColdPoolField implements AirMassSource {

    // Immutable snapshot published on every structural mutation; see FrontField for the rationale.
    private volatile List<ColdPool> pools = Collections.emptyList();

    public synchronized void add(ColdPool pool) {
        if (pool == null) return;
        ArrayList<ColdPool> copy = new ArrayList<ColdPool>(pools);
        copy.add(pool);
        pools = Collections.unmodifiableList(copy);
    }

    public synchronized void clear() {
        pools = Collections.emptyList();
    }

    public List<ColdPool> pools() {
        return pools;
    }

    public ColdPool get(long stormId) {
        for (ColdPool pool : pools) {
            if (pool.stormId() == stormId) return pool;
        }
        return null;
    }

    public synchronized void remove(long stormId) {
        ArrayList<ColdPool> copy = new ArrayList<ColdPool>();
        boolean removed = false;
        for (ColdPool pool : pools) {
            if (pool.stormId() == stormId) {
                removed = true;
            } else {
                copy.add(pool);
            }
        }
        if (removed) pools = Collections.unmodifiableList(copy);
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

    /**
     * Directional outflow influence for inflow cutoff. A pool directly upwind has full weight, a pool directly
     * downwind has zero weight, and a side-on pool is half weight. A zero wind vector falls back to the isotropic
     * overlap value.
     */
    public double inflowCutoffAt(double x, double z, long ignoredStormId, double windXMps, double windZMps) {
        double windLength = Math.sqrt(windXMps * windXMps + windZMps * windZMps);
        if (windLength <= 1.0E-9D) return influenceAt(x, z, ignoredStormId);
        double best = 0.0D;
        for (ColdPool pool : pools) { // snapshot reference: the published list is never mutated in place

            if (pool.stormId() == ignoredStormId) continue;
            double dx = pool.x() - x;
            double dz = pool.z() - z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance <= 1.0E-9D) {
                best = Math.max(best, pool.influenceAt(x, z));
                continue;
            }
            double alignment = -(dx * windXMps + dz * windZMps) / (distance * windLength);
            double directionWeight = 0.5D * (1.0D + alignment);
            best = Math.max(best, pool.influenceAt(x, z) * directionWeight);
        }
        return best;
    }

    private ColdPool strongestAt(double x, double z, long ignoredStormId) {
        ColdPool strongest = null;
        double influence = 0.0D;
        for (ColdPool pool : pools) { // snapshot reference: the published list is never mutated in place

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
