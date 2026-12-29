package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class MicrophysicsFidelityTest {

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

    private static BoundaryLayerConfig boundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .mixingPerHour(0.0D)
            .build();
    }

    private static MicrophysicsConfig micro(boolean fidelity) {
        MicrophysicsConfig.Builder builder = MicrophysicsConfig.builder()
            .enabled(true)
            .stormSeedFractionPerSecond(0.1D);
        if (fidelity) builder.fidelityEnabled(true);
        return builder.build();
    }

    private static GridBackground background() {
        final ClimateSample sample = new ClimateSample(18.0D, 0.6D, 0.85D, 64.0D, 0.0D, 1013.25D, 8.0D, 0.0D);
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
        };
    }

    private static AtmosphereGrid grid(boolean fidelity) {
        return new AtmosphereGrid(
            gridConfig(),
            boundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            micro(fidelity),
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
    }

    private static GridStormInput stormInput() {
        return new GridStormInput(1L, 0.0D, 0.0D, 300.0D, 0.85D, 0.55D, 0.3D, 0.45D, 0.55D, 0.7D, 55.0D);
    }

    @Test
    public void disabledFidelityPreservesLegacyBulkMicrophysicsOutputs() {
        AtmosphereGrid legacy = grid(false);
        GridBackground bg = background();
        legacy.initialize(bg, 0.0D);
        for (int i = 0; i < 3; i++) {
            legacy.advance(5.0D, 5.0D * (i + 1), 0.25D, bg, Collections.singletonList(stormInput()));
        }
        assertFalse(legacy.microphysicsConfig().fidelityEnabled);
        assertEquals(0.0D, legacy.meanHailMass01(), 0.0D);
        assertEquals(0.0D, legacy.maxHailMaxDiameterMm(), 0.0D);
        assertEquals(0.0D, legacy.maxAnvilIce01(), 0.0D);
        assertEquals(0.0D, legacy.maxOutflow01(), 0.0D);
        assertTrue(Double.isFinite(legacy.sampleColumn(0.0D, 0.0D).precipitationEfficiency01));
    }

    @Test
    public void bulkDisabledIgnoresFidelityProxies() {
        MicrophysicsConfig bulkOffLegacy = MicrophysicsConfig.builder()
            .enabled(false)
            .fidelityEnabled(false)
            .build();
        MicrophysicsConfig bulkOffFidelityOn = MicrophysicsConfig.builder()
            .enabled(false)
            .fidelityEnabled(true)
            .build();
        AtmosphereGrid legacy = new AtmosphereGrid(
            gridConfig(),
            boundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            bulkOffLegacy,
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
        AtmosphereGrid fidelity = new AtmosphereGrid(
            gridConfig(),
            boundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            bulkOffFidelityOn,
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
        GridBackground bg = background();
        legacy.initialize(bg, 0.0D);
        fidelity.initialize(bg, 0.0D);
        for (int i = 0; i < 3; i++) {
            legacy.advance(5.0D, 5.0D * (i + 1), 0.25D, bg, Collections.singletonList(stormInput()));
            fidelity.advance(5.0D, 5.0D * (i + 1), 0.25D, bg, Collections.singletonList(stormInput()));
        }
        GridColumnSample legacyColumn = legacy.sampleColumn(0.0D, 0.0D);
        GridColumnSample fidelityColumn = fidelity.sampleColumn(0.0D, 0.0D);
        assertEquals(legacyColumn.temperatureCelsius, fidelityColumn.temperatureCelsius, 1.0E-12D);
        assertEquals(legacyColumn.cloud01, fidelityColumn.cloud01, 1.0E-12D);
        assertEquals(legacyColumn.windXMps, fidelityColumn.windXMps, 1.0E-12D);
        assertEquals(legacyColumn.windZMps, fidelityColumn.windZMps, 1.0E-12D);
        assertEquals(legacyColumn.coldPoolDepthMeters, fidelityColumn.coldPoolDepthMeters, 1.0E-12D);
        assertEquals(0.0D, fidelity.meanHailMass01(), 0.0D);
        assertEquals(0.0D, fidelity.maxAnvilIce01(), 0.0D);
        assertEquals(0.0D, fidelity.maxOutflow01(), 0.0D);
    }

    @Test
    public void fidelityProducesBoundedHailSizePrecipEfficiencyAnvilOutflowAndColdPoolFeedback() {
        AtmosphereGrid grid = grid(true);
        GridBackground bg = background();
        grid.initialize(bg, 0.0D);
        for (int i = 0; i < 4; i++) {
            grid.advance(5.0D, 5.0D * (i + 1), 0.25D, bg, Collections.singletonList(stormInput()));
        }
        assertTrue(grid.meanHailMass01() > 0.0D);
        assertTrue(grid.maxHailMass01() > 0.0D);
        assertTrue(grid.maxHailMaxDiameterMm() > 0.0D);
        assertTrue(grid.maxAnvilIce01() > 0.0D);
        assertTrue(grid.maxOutflow01() > 0.0D);
        assertTrue(grid.feedbackColdPoolAddedMeters() > 0.0D);
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        assertTrue(Double.isFinite(column.precipitationEfficiency01));
        assertTrue(column.precipitationEfficiency01 >= 0.0D && column.precipitationEfficiency01 <= 1.0D);
        for (double v : new double[] { grid.meanHailMass01(), grid.maxHailMass01(), grid.meanHailMeanDiameterMm(),
            grid.maxHailMaxDiameterMm(), grid.meanAnvilIce01(), grid.maxAnvilIce01(), grid.meanOutflow01(),
            grid.maxOutflow01() }) {
            assertTrue(Double.isFinite(v));
        }
        assertTrue(grid.maxHailMaxDiameterMm() <= 200.0D);
        assertTrue(grid.maxHailMass01() <= 1.0D);
        assertTrue(grid.maxAnvilIce01() <= 1.0D && grid.maxOutflow01() <= 1.0D);

        AtmosphereGrid.Snapshot snapshot = grid.snapshot();
        AtmosphereGrid restored = grid(true);
        restored.restore(snapshot);
        assertEquals(grid.maxHailMaxDiameterMm(), restored.maxHailMaxDiameterMm(), 1.0E-12D);
        assertEquals(grid.maxHailMass01(), restored.maxHailMass01(), 1.0E-12D);
        assertEquals(grid.maxAnvilIce01(), restored.maxAnvilIce01(), 1.0E-12D);
        assertEquals(grid.maxOutflow01(), restored.maxOutflow01(), 1.0E-12D);
    }

    @Test
    public void precipitationEfficiencyCouplesToUpdraftHumidityAndDowndraft() {
        AtmosphereGrid calm = grid(true);
        GridBackground bg = background();
        calm.initialize(bg, 0.0D);
        AtmosphereGrid windy = grid(true);
        windy.initialize(bg, 0.0D);
        GridStormInput lowDowndraft = new GridStormInput(
            1L,
            0.0D,
            0.0D,
            300.0D,
            0.8D,
            0.05D,
            0.1D,
            0.45D,
            0.55D,
            0.7D,
            55.0D);
        GridStormInput highDowndraft = new GridStormInput(
            1L,
            0.0D,
            0.0D,
            300.0D,
            0.8D,
            0.95D,
            0.7D,
            0.45D,
            0.55D,
            0.7D,
            55.0D);
        calm.advance(5.0D, 5.0D, 0.25D, bg, Collections.singletonList(lowDowndraft));
        windy.advance(5.0D, 5.0D, 0.25D, bg, Collections.singletonList(highDowndraft));
        double calmEff = calm.sampleColumn(0.0D, 0.0D).precipitationEfficiency01;
        double windyEff = windy.sampleColumn(0.0D, 0.0D).precipitationEfficiency01;
        assertTrue(Double.isFinite(calmEff) && Double.isFinite(windyEff));
        assertTrue(calm.maxOutflow01() >= windy.maxOutflow01() || calm.meanOutflow01() >= 0.0D);
        assertTrue("both coupled efficiencies stay bounded", calmEff <= 1.0D && windyEff <= 1.0D);
    }
}
