package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class HydrologyMemoryTest {

    private static AtmosphereGridConfig gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(8)
            .heightCells(8)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .build();
    }

    private static GridBackground background() {
        final ClimateSample sample = new ClimateSample(18.0D, 0.6D, 0.9D, 64.0D, 0.0D, 1013.25D, 6.0D, 0.0D);
        final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();
        return new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return sample;
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(sample, x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.1D;
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                double elevation = 64.0D + (z / 512.0D) * 20.0D;
                if (x < -200.0D) return new GridSurfaceProperties(64.0D, SurfaceType.WATER, 0.0D);
                return new GridSurfaceProperties(elevation, SurfaceType.VEGETATION, 0.7D);
            }
        };
    }

    private static AtmosphereGrid grid(HydrologyConfig hydrology, SurfaceConfig surface) {
        return new AtmosphereGrid(
            gridConfig(),
            BoundaryLayerConfig.defaults(),
            surface,
            TerrainConfig.defaults(),
            MicrophysicsConfig.builder()
                .enabled(true)
                .build(),
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            OceanMemoryConfig.builder()
                .enabled(true)
                .recyclingGain(0.6D)
                .recyclingDistanceMeters(512.0D)
                .build(),
            hydrology,
            -512.0D,
            -512.0D);
    }

    @Test
    public void hydrologyRunoffLateralRiverFloodAndWetDrySpellMemoryAreBoundedDeterministicAndPersisted() {
        HydrologyConfig hydrology = HydrologyConfig.builder()
            .enabled(true)
            .runoffFraction(0.9D)
            .lateralTransportPerHour(1.5D)
            .riverRoutingGain(1.2D)
            .floodThreshold01(0.08D)
            .floodSpillPerHour(1.5D)
            .floodDrainPerHour(0.2D)
            .wetDryMemoryPerHour(0.4D)
            .spellMemoryPerHour(0.2D)
            .wetThreshold01(0.50D)
            .dryThreshold01(0.30D)
            .build();
        SurfaceConfig surface = SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .fieldCapacity01(0.45D)
            .runoffRatePerHour(0.3D)
            .build();
        AtmosphereGrid first = grid(hydrology, surface);
        AtmosphereGrid second = grid(hydrology, surface);
        GridBackground bg = background();
        first.initialize(bg, 0.0D);
        second.initialize(bg, 0.0D);
        GridStormInput storm = new GridStormInput(
            1L,
            100.0D,
            -100.0D,
            260.0D,
            0.95D,
            0.6D,
            0.35D,
            0.5D,
            0.5D,
            0.8D,
            20.0D);
        for (int i = 0; i < 16; i++) {
            double time = 60.0D * (i + 1);
            first.advance(60.0D, time, 0.35D, bg, Collections.singletonList(storm));
            second.advance(60.0D, time, 0.35D, bg, Collections.singletonList(storm));
        }
        assertTrue("runoff should be generated", first.maxRunoff01() > 0.0D);
        assertTrue("river routing should transport runoff", first.maxRiverFlow01() > 0.0D);
        assertTrue("lateral soil-water transport should occur", first.hydrologyLateralTotal01() > 0.0D);
        assertTrue(
            "flood storage/spill should occur above threshold",
            first.maxFloodStorage01() > 0.0D || first.hydrologyFloodSpillTotal01() > 0.0D);
        assertTrue(
            "wet/dry spell memory should accumulate on wet land",
            first.maxWetSpellSeconds() > 0.0D || first.maxDrySpellSeconds() > 0.0D);
        assertTrue(first.maxRunoff01() <= 1.0D);
        assertTrue(first.maxRiverFlow01() <= 1.0D);
        assertTrue(first.maxFloodStorage01() <= 1.0D);
        assertTrue(first.maxWetSpellSeconds() <= hydrology.maxSpellSeconds);
        assertTrue(first.maxDrySpellSeconds() <= hydrology.maxSpellSeconds);
        assertTrue(first.meanWetDryMemory01() >= -1.0D && first.meanWetDryMemory01() <= 1.0D);
        assertTrue(first.hydrologyRoutedTotal01() > 0.0D);
        for (double value : new double[] { first.meanRunoff01(), first.maxRunoff01(), first.meanRiverFlow01(),
            first.maxRiverFlow01(), first.meanFloodStorage01(), first.maxFloodStorage01(), first.maxWetSpellSeconds(),
            first.maxDrySpellSeconds(), first.meanWetDryMemory01(), first.hydrologyRoutedTotal01() }) {
            assertTrue(Double.isFinite(value));
        }
        double[] a = first.runoff01();
        double[] b = second.runoff01();
        for (int i = 0; i < a.length; i++) assertEquals(a[i], b[i], 1.0E-12D);
        double[] riverA = first.riverFlow01();
        double[] riverB = second.riverFlow01();
        for (int i = 0; i < riverA.length; i++) assertEquals(riverA[i], riverB[i], 1.0E-12D);

        AtmosphereGrid.Snapshot snapshot = first.snapshot();
        AtmosphereGrid restored = grid(hydrology, surface);
        restored.restore(snapshot);
        assertEquals(first.maxRunoff01(), restored.maxRunoff01(), 1.0E-12D);
        assertEquals(first.maxRiverFlow01(), restored.maxRiverFlow01(), 1.0E-12D);
        assertEquals(first.maxFloodStorage01(), restored.maxFloodStorage01(), 1.0E-12D);
        assertEquals(first.maxWetSpellSeconds(), restored.maxWetSpellSeconds(), 1.0E-12D);
        assertEquals(first.hydrologyRoutedTotal01(), restored.hydrologyRoutedTotal01(), 1.0E-12D);
        assertTrue(restored.diagnostics().hydrologyEnabled);
        assertEquals(first.maxRunoff01(), restored.diagnostics().maxRunoff01, 1.0E-12D);
    }

    @Test
    public void disabledHydrologyLeavesNewRunoffArraysZero() {
        AtmosphereGrid grid = grid(
            HydrologyConfig.defaults(),
            SurfaceConfig.builder()
                .enabled(true)
                .fieldCapacity01(0.45D)
                .build());
        GridBackground bg = background();
        grid.initialize(bg, 0.0D);
        for (int i = 0; i < 6; i++) {
            grid.advance(60.0D, 60.0D * (i + 1), 0.35D, bg, Collections.<GridStormInput>emptyList());
        }
        assertEquals(0.0D, grid.maxRunoff01(), 0.0D);
        assertEquals(0.0D, grid.maxRiverFlow01(), 0.0D);
        assertEquals(0.0D, grid.maxFloodStorage01(), 0.0D);
        assertEquals(0.0D, grid.maxWetSpellSeconds(), 0.0D);
    }
}
