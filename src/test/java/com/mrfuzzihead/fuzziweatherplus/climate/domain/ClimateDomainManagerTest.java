package com.mrfuzzihead.fuzziweatherplus.climate.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;

public class ClimateDomainManagerTest {

    private static ClimateSample makeSample(double temp, double hum) {
        return new ClimateSample(temp, 0.5D, hum, 64.0D, 0.0D, 1013.25D, 0.0D, 0.0D);
    }

    private static ClimateDomainConfig config() {
        return ClimateDomainConfig.builder()
            .enabled(true)
            .maxDomains(2)
            .maxActiveRegions(2)
            .blendDistanceMeters(100.0D)
            .maxChunkSamplesPerStep(2)
            .build();
    }

    @Test
    public void lazyRegionsBlendBoundedlyWithAnalyticEdgeFallbackAndMultiDimensionRouting() {
        ClimateDomainManager manager = new ClimateDomainManager(config());
        ClimateDomainId overworld = ClimateDomainId.of(0);
        ClimateDomainId nether = new ClimateDomainId(-1, "nether");
        manager.registerDomain(overworld, new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(1.0D, 0.2D);
            }
        });
        manager.registerDomain(nether, new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(90.0D, 0.9D);
            }
        });
        manager.addRegion(overworld, 1L, 0.0D, 0.0D, 100.0D, new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(20.0D, 0.6D);
            }
        }, false);
        manager.addRegion(overworld, 2L, 120.0D, 0.0D, 100.0D, new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(30.0D, 0.8D);
            }
        }, false);
        ClimateSample edge = manager.sample(overworld, 1000.0D, 1000.0D, 0.0D);
        assertEquals(1.0D, edge.temperatureCelsius, 0.0D);
        assertEquals(1L, manager.fallbackCount());
        assertEquals(0, manager.activeRegionCount(overworld));
        manager.activateRegionsAround(overworld, -100.0D, 0.0D, 0.0D);
        assertEquals(1, manager.activeRegionCount(overworld));
        assertEquals(1L, manager.lazyActivationCount());
        assertEquals(20.0D, manager.sample(overworld, 0.0D, 0.0D, 0.0D).temperatureCelsius, 0.0D);
        manager.activateRegionsAround(overworld, 220.0D, 0.0D, 1.0D);
        assertEquals(2, manager.activeRegionCount(overworld));
        ClimateSample blended = manager.sample(overworld, 60.0D, 0.0D, 1.0D);
        assertTrue(blended.temperatureCelsius > 20.0D && blended.temperatureCelsius < 30.0D);
        assertEquals(1L, manager.blendedCount());
        assertEquals(90.0D, manager.sample(nether, 5000.0D, 5000.0D, 0.0D).temperatureCelsius, 0.0D);
        ClimateDomainManager.Snapshot snap = manager.snapshot();
        assertNotNull(snap);
        ClimateDomainManager restored = new ClimateDomainManager(config());
        Map<ClimateDomainId, ClimateDomainManager.ClimateSource> edges = new HashMap<ClimateDomainId, ClimateDomainManager.ClimateSource>();
        Map<Long, ClimateDomainManager.ClimateSource> regions = new HashMap<Long, ClimateDomainManager.ClimateSource>();
        ClimateDomainManager.ClimateSource edge0 = new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(1.0D, 0.2D);
            }
        };
        edges.put(overworld, edge0);
        regions.put(Long.valueOf(1L), new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(20.0D, 0.6D);
            }
        });
        regions.put(Long.valueOf(2L), new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(30.0D, 0.8D);
            }
        });
        restored.restore(snap, edges, regions);
        assertEquals(2, restored.domainCount());
        assertEquals(2, restored.activeRegionCount(overworld));
    }

    @Test
    public void domainEvictionIsBoundedAndChunkAdapterEnforcesBorderChunkAndBudgetFallbacks() {
        ClimateDomainManager manager = new ClimateDomainManager(config());
        for (int d = 0; d < 4; d++) {
            final int value = d;
            manager.registerDomain(ClimateDomainId.of(d), new ClimateDomainManager.ClimateSource() {

                @Override
                public ClimateSample sample(double x, double z, double t) {
                    return makeSample(value, 0.1D);
                }
            });
        }
        assertEquals(2, manager.domainCount());
        assertEquals(2L, manager.evictedDomainCount());
        final ClimateDomainId id = ClimateDomainId.of(10);
        manager.registerDomain(id, new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(5.0D, 0.5D);
            }
        });
        manager.addRegion(id, 1L, 0.0D, 0.0D, 100.0D, new ClimateDomainManager.ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double t) {
                return makeSample(25.0D, 0.7D);
            }
        }, true);
        final boolean[] loaded = { true };
        final boolean[] insideBorder = { true };
        ChunkAwareClimateDomainAdapter adapter = new ChunkAwareClimateDomainAdapter(
            config(),
            manager,
            id,
            new ChunkAwareClimateDomainAdapter.ChunkQuery() {

                @Override
                public int dimensionId() {
                    return 10;
                }

                @Override
                public boolean isChunkLoaded(int cx, int cz) {
                    return loaded[0];
                }

                @Override
                public boolean isInsideWorldBorder(double x, double z) {
                    return insideBorder[0];
                }
            });
        adapter.beginStep();
        assertEquals(25.0D, adapter.sample(0.0D, 0.0D, 0.0D).temperatureCelsius, 0.0D);
        assertEquals(25.0D, adapter.sample(1.0D, 0.0D, 0.0D).temperatureCelsius, 0.0D);
        assertEquals(5.0D, adapter.sample(2.0D, 0.0D, 0.0D).temperatureCelsius, 0.0D);
        assertTrue(adapter.budgetFallbacks() >= 1L);
        adapter.beginStep();
        loaded[0] = false;
        assertEquals(5.0D, adapter.sample(0.0D, 0.0D, 0.0D).temperatureCelsius, 0.0D);
        assertEquals(1L, adapter.unloadedFallbacks());
        loaded[0] = true;
        insideBorder[0] = false;
        assertEquals(5.0D, adapter.sample(0.0D, 0.0D, 0.0D).temperatureCelsius, 0.0D);
        assertEquals(1L, adapter.borderFallbacks());
        assertTrue(
            adapter.summary()
                .contains("domains dim=10"));
        assertTrue(adapter.chunkQueries() >= 3L);
    }
}
