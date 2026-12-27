package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonTracker;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class OceanMemoryTest {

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

    private static GridBackground coastBackground() {
        final ClimateSample sample = new ClimateSample(18.0D, 0.6D, 0.8D, 64.0D, 0.0D, 1013.25D, 6.0D, 0.0D);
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
                return 0.0D;
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                if (x < 0.0D) return new GridSurfaceProperties(64.0D, SurfaceType.WATER, 0.0D);
                return new GridSurfaceProperties(64.0D, SurfaceType.VEGETATION, 0.6D);
            }

            @Override
            public double yearFraction(double timeSeconds) {
                return 0.2D;
            }
        };
    }

    private static AtmosphereGrid grid(OceanMemoryConfig ocean, HydrologyConfig hydrology) {
        return new AtmosphereGrid(
            gridConfig(),
            BoundaryLayerConfig.builder()
                .heatingCPerHour(0.0D)
                .coolingCPerHour(0.0D)
                .moistureFluxPerHour(0.0D)
                .mixingPerHour(0.0D)
                .build(),
            SurfaceConfig.builder()
                .enabled(true)
                .latitudeDegrees(35.0D)
                .build(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.builder()
                .enabled(true)
                .build(),
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            ocean,
            hydrology,
            -512.0D,
            -512.0D);
    }

    private static ClimateRegimeModel.Envelope regime(double time) {
        ClimateRegimeConfig cfg = ClimateRegimeConfig.builder()
            .enabled(true)
            .build();
        SeasonTracker tracker = new SeasonTracker(14.0D, false);
        return ClimateRegimeModel.targetEnvelope(cfg, 11L, time, tracker.sample(Math.round(time * 20.0D)));
    }

    @Test
    public void disabledOceanAndHydrologyLeaveLegacyArraysAtZero() {
        AtmosphereGrid grid = grid(OceanMemoryConfig.defaults(), HydrologyConfig.defaults());
        GridBackground bg = coastBackground();
        grid.initialize(bg, 0.0D);
        for (int i = 1; i <= 6; i++) {
            grid.advance(60.0D, i * 60.0D, 0.3D, bg, Collections.<GridStormInput>emptyList(), regime(i * 60.0D));
        }
        assertEquals(0.0D, grid.maxAbsSstAnomalyC(), 0.0D);
        assertEquals(0.0D, grid.maxOceanCurrentMps(), 0.0D);
        assertEquals(0.0D, grid.maxLandOceanRecycling01(), 0.0D);
        assertEquals(0.0D, grid.maxRunoff01(), 0.0D);
        assertEquals(0.0D, grid.maxRiverFlow01(), 0.0D);
        assertEquals(0.0D, grid.maxFloodStorage01(), 0.0D);
        assertEquals(0.0D, grid.oceanRecycledMoistureTotal01(), 0.0D);
    }

    @Test
    public void oceanSstCurrentsHeatTransportRecyclingAreBoundedCoupledDeterministicAndPersisted() {
        OceanMemoryConfig ocean = OceanMemoryConfig.builder()
            .enabled(true)
            .sstRelaxPerHour(0.5D)
            .maxSstAnomalyC(4.0D)
            .heatTransportGain(0.5D)
            .currentSpeedMps(0.5D)
            .maxCurrentMps(1.0D)
            .recyclingGain(0.8D)
            .recyclingDistanceMeters(256.0D)
            .recyclingMoisturePerSecond(0.01D)
            .maxRecycling01(0.8D)
            .build();
        HydrologyConfig hydrology = HydrologyConfig.defaults();
        AtmosphereGrid first = grid(ocean, hydrology);
        AtmosphereGrid second = grid(ocean, hydrology);
        GridBackground bg = coastBackground();
        first.initialize(bg, 0.0D);
        second.initialize(bg, 0.0D);
        first.setClimateSeed(55L);
        second.setClimateSeed(55L);
        for (int i = 0; i < 20; i++) {
            double time = 60.0D * (i + 1);
            first.advance(60.0D, time, 0.3D, bg, Collections.<GridStormInput>emptyList(), regime(time));
            second.advance(60.0D, time, 0.3D, bg, Collections.<GridStormInput>emptyList(), regime(time));
        }
        assertTrue(first.maxAbsSstAnomalyC() > 0.0D);
        assertTrue(first.maxAbsSstAnomalyC() <= ocean.maxSstAnomalyC + 1.0E-9D);
        assertTrue(first.maxOceanCurrentMps() > 0.0D);
        assertTrue(first.maxOceanCurrentMps() <= ocean.maxCurrentMps + 1.0E-9D);
        assertTrue(first.maxLandOceanRecycling01() > 0.0D);
        assertTrue(first.maxLandOceanRecycling01() <= ocean.maxRecycling01 + 1.0E-9D);
        assertTrue(first.oceanRecycledMoistureTotal01() > 0.0D);
        assertTrue(first.maxAbsOceanHeatTransport01() <= 1.0D);
        assertTrue(first.meanOceanHeatTransport01() != 0.0D || first.maxAbsSstAnomalyC() > 0.0D);
        for (double value : new double[] { first.meanSstAnomalyC(), first.meanOceanHeatTransport01(),
            first.meanLandOceanRecycling01(), first.maxOceanCurrentMps(), first.oceanRecycledMoistureTotal01() }) {
            assertTrue(Double.isFinite(value));
        }
        double[] firstSst = first.oceanSstAnomalyC();
        double[] secondSst = second.oceanSstAnomalyC();
        assertEquals(firstSst.length, secondSst.length);
        for (int i = 0; i < firstSst.length; i++) assertEquals(firstSst[i], secondSst[i], 1.0E-12D);

        AtmosphereGrid.Snapshot snapshot = first.snapshot();
        AtmosphereGrid restored = grid(ocean, hydrology);
        restored.setClimateSeed(55L);
        restored.restore(snapshot);
        assertEquals(first.maxAbsSstAnomalyC(), restored.maxAbsSstAnomalyC(), 1.0E-12D);
        assertEquals(first.maxOceanCurrentMps(), restored.maxOceanCurrentMps(), 1.0E-12D);
        assertEquals(first.maxLandOceanRecycling01(), restored.maxLandOceanRecycling01(), 1.0E-12D);
        assertEquals(first.oceanRecycledMoistureTotal01(), restored.oceanRecycledMoistureTotal01(), 1.0E-12D);
        assertTrue(restored.diagnostics().oceanMemoryEnabled);
        assertTrue(restored.diagnostics().meanSstAnomalyC == first.meanSstAnomalyC());
        assertTrue(restored.diagnostics().maxOceanCurrentMps == first.maxOceanCurrentMps());
    }

    @Test
    public void oceanCurrentVectorMagnitudeRespectsHardCapWhenComponentsWouldBothSaturate() {
        OceanMemoryConfig ocean = OceanMemoryConfig.builder()
            .enabled(true)
            .currentSpeedMps(3.0D)
            .maxCurrentMps(1.0D)
            .currentMeanderGain(1.0D)
            .sstRelaxPerHour(0.5D)
            .recyclingGain(0.5D)
            .build();
        AtmosphereGrid grid = grid(ocean, HydrologyConfig.defaults());
        GridBackground bg = coastBackground();
        grid.initialize(bg, 0.0D);
        grid.setClimateSeed(7L);
        double maxObserved = 0.0D;
        for (int i = 0; i < 24; i++) {
            double time = 60.0D * (i + 1);
            grid.advance(60.0D, time, 0.3D, bg, Collections.<GridStormInput>emptyList(), regime(time));
            maxObserved = Math.max(maxObserved, grid.maxOceanCurrentMps());
            assertTrue(grid.maxOceanCurrentMps() <= ocean.maxCurrentMps + 1.0E-9D);
        }
        assertTrue("ocean current vector should reach the configured cap without exceeding it", maxObserved > 0.5D);
        assertTrue(maxObserved <= ocean.maxCurrentMps + 1.0E-9D);
    }
}
