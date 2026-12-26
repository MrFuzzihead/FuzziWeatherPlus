package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class MicrophysicsTest {

    private static AtmosphereGridConfig gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .thermalWindCoupling(0.0D)
            .frontogenesisGain(0.0D)
            .jetVerticalMps(0.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D)
            .build();
    }

    private static BoundaryLayerConfig calmBoundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D)
            .build();
    }

    private static SurfaceConfig surfaceEnabled() {
        return SurfaceConfig.builder()
            .enabled(true)
            .snowGainMetersPerSecond(0.01D)
            .moistureGainPerSecond(0.01D)
            .build();
    }

    private static GridBackground constant(final double temp, final double humidity, final SurfaceType type) {
        final ClimateSample sample = new ClimateSample(temp, 0.5D, humidity, 64.0D, 0.0D, 1013.25D, 0.0D, 0.0D);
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
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return new GridSurfaceProperties(64.0D, type, type == SurfaceType.VEGETATION ? 0.6D : 0.0D);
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

    private static List<GridStormInput> storm() {
        return Collections.singletonList(new GridStormInput(1L, 0.0D, 0.0D, 900.0D, 1.0D, 0.5D, 0.3D));
    }

    private static AtmosphereGrid grid(MicrophysicsConfig micro, SurfaceConfig surface) {
        return new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            surface,
            TerrainConfig.defaults(),
            micro,
            -1024.0D,
            -1024.0D);
    }

    @Test
    public void warmPhaseConvertsCloudToRainAndProducesReflectivity() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .build();
        GridBackground bg = constant(25.0D, 0.7D, SurfaceType.LAND);
        AtmosphereGrid grid = grid(micro, SurfaceConfig.defaults());
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, storm());
        GridDiagnostics diagnostics = grid.diagnostics();
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        assertTrue(diagnostics.microphysicsEnabled);
        assertTrue("warm phase should produce rain: maxRain=" + diagnostics.maxRain01, diagnostics.maxRain01 > 0.0D);
        assertTrue("warm phase should keep cloud liquid", diagnostics.meanCloudLiquid01 > 0.0D);
        assertTrue("rain should produce a reflectivity proxy", diagnostics.maxReflectivityDbz > 0.0D);
        assertTrue(column.precipitationFlux01 >= 0.0D);
        assertTrue(column.reflectivityDbz >= 0.0D && column.reflectivityDbz <= micro.maxReflectivityDbz);
        assertTrue(column.freezingLevelMeters > column.elevationMeters);
        assertTrue(column.snowLevelMeters <= column.freezingLevelMeters);
        assertTrue(Double.isFinite(column.precipitationEfficiency01));
        assertTrue(column.precipitationEfficiency01 >= 0.0D && column.precipitationEfficiency01 <= 1.0D);
    }

    @Test
    public void coldPhaseProducesSnowIceAndGraupelWithLowerSnowLevel() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .rimingPerSecond(0.2D)
            .graupelFraction(0.5D)
            .build();
        GridBackground bg = constant(-5.0D, 0.8D, SurfaceType.ICE);
        AtmosphereGrid grid = grid(micro, SurfaceConfig.defaults());
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.0D, bg, storm());
        GridDiagnostics diagnostics = grid.diagnostics();
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        assertTrue("cold phase should hold snow", diagnostics.maxSnow01 > 0.0D);
        assertTrue("cold phase should hold cloud ice", diagnostics.meanCloudIce01 > 0.0D);
        assertTrue("supercooled riming should produce graupel/hail proxy", diagnostics.maxGraupel01 > 0.0D);
        assertTrue("snow should dominate rain in the cold column", diagnostics.maxSnow01 >= diagnostics.maxRain01);
        assertTrue(
            "snow level should be near/below freezing level",
            column.snowLevelMeters <= column.freezingLevelMeters);
        assertTrue(
            "cold surface should not report rain",
            column.surfaceRainRate01 == 0.0D || column.surfaceRainRate01 < 0.001D);
        assertEquals(0.0D, column.freezingLevelMeters - column.elevationMeters, 1.0E-6D);
    }

    @Test
    public void meltingConvertsFallingSnowToRainInWarmLayers() {
        MicrophysicsConfig noMelt = MicrophysicsConfig.builder()
            .enabled(true)
            .meltingPerSecond(0.0D)
            .build();
        MicrophysicsConfig withMelt = MicrophysicsConfig.builder()
            .enabled(true)
            .meltingPerSecond(0.2D)
            .build();
        GridBackground bg = constant(12.0D, 0.75D, SurfaceType.LAND);
        AtmosphereGrid baseline = grid(noMelt, SurfaceConfig.defaults());
        AtmosphereGrid melting = grid(withMelt, SurfaceConfig.defaults());
        baseline.initialize(bg, 0.0D);
        melting.initialize(bg, 0.0D);
        for (int step = 0; step < 5; step++) {
            baseline.advance(5.0D, 5.0D * (step + 1), 0.25D, bg, storm());
            melting.advance(5.0D, 5.0D * (step + 1), 0.25D, bg, storm());
        }
        // Both grids seed snow at cold upper levels; warm-layer melting should increase lower rain/melting loss
        // and reduce snow loading relative to the no-melt run.
        GridDiagnostics baselineDiag = baseline.diagnostics();
        GridDiagnostics meltDiag = melting.diagnostics();
        assertTrue(
            "warm layers should melt snow into rain",
            meltDiag.meanReflectivityDbz > 0.0D && meltDiag.maxRain01 > 0.0D);
        assertTrue("melting should not increase snow loading", meltDiag.maxSnow01 <= baselineDiag.maxSnow01 + 1.0E-6D);
    }

    @Test
    public void subCloudEvaporationCoolsDriesAirAndReducesPrecipitation() {
        MicrophysicsConfig evaporating = MicrophysicsConfig.builder()
            .enabled(true)
            .evaporationPerSecond(0.2D)
            .evaporationRhThreshold(0.85D)
            .evaporationCoolingCPerFraction(8.0D)
            .evaporationMoisteningGain(1.0D)
            .build();
        MicrophysicsConfig dry = MicrophysicsConfig.builder()
            .enabled(true)
            .evaporationPerSecond(0.0D)
            .build();
        GridBackground bg = constant(25.0D, 0.2D, SurfaceType.LAND);
        AtmosphereGrid evapGrid = grid(evaporating, SurfaceConfig.defaults());
        AtmosphereGrid dryGrid = grid(dry, SurfaceConfig.defaults());
        evapGrid.initialize(bg, 0.0D);
        dryGrid.initialize(bg, 0.0D);
        evapGrid.advance(5.0D, 5.0D, 0.25D, bg, storm());
        dryGrid.advance(5.0D, 5.0D, 0.25D, bg, storm());
        GridColumnSample evap = evapGrid.sampleColumn(0.0D, 0.0D);
        GridColumnSample dryColumn = dryGrid.sampleColumn(0.0D, 0.0D);
        assertTrue("dry sub-cloud air should evaporate hydrometeors", evap.subCloudEvaporation01 > 0.0D);
        assertTrue("evaporation should cool the column", evap.temperatureCelsius < dryColumn.temperatureCelsius);
        assertTrue("evaporation should moisten the column", evap.relativeHumidity > dryColumn.relativeHumidity);
        assertTrue("evaporation should lower reflectivity", evap.reflectivityDbz < dryColumn.reflectivityDbz + 1.0E-6D);
    }

    @Test
    public void precipitationAccumulatesAsSurfaceRainOrSnow() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .build();
        SurfaceConfig surface = surfaceEnabled();

        GridBackground warmBg = constant(18.0D, 0.7D, SurfaceType.LAND);
        AtmosphereGrid warm = grid(micro, surface);
        warm.initialize(warmBg, 0.0D);
        double warmMoistureBefore = warm.surfaceMoistureAt(0.0D, 0.0D);
        for (int step = 0; step < 8; step++) {
            warm.advance(5.0D, 5.0D * (step + 1), 0.25D, warmBg, storm());
        }
        assertTrue(
            "rain should reach the surface and moisten it",
            warm.surfaceMoistureAt(0.0D, 0.0D) > warmMoistureBefore);
        assertTrue("warm surface should report rain", warm.surfaceRainRateAt(0.0D, 0.0D) > 0.0D);

        GridBackground coldBg = constant(-6.0D, 0.8D, SurfaceType.ICE);
        AtmosphereGrid cold = grid(micro, surface);
        cold.initialize(coldBg, 0.0D);
        double snowBefore = cold.snowDepthAt(0.0D, 0.0D);
        for (int step = 0; step < 8; step++) {
            cold.advance(5.0D, 5.0D * (step + 1), 0.0D, coldBg, storm());
        }
        assertTrue("snow should reach the cold surface and accumulate", cold.snowDepthAt(0.0D, 0.0D) > snowBefore);
        assertTrue("cold surface should report snow", cold.surfaceSnowRateAt(0.0D, 0.0D) > 0.0D);
    }

    @Test
    public void disabledMicrophysicsPreservesM6p2dCloudProxyBehavior() {
        AtmosphereGrid grid = grid(MicrophysicsConfig.defaults(), SurfaceConfig.defaults());
        GridBackground bg = constant(20.0D, 0.7D, SurfaceType.LAND);
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, storm());
        GridDiagnostics diagnostics = grid.diagnostics();
        assertFalse(diagnostics.microphysicsEnabled);
        assertEquals(0.0D, diagnostics.maxRain01, 0.0D);
        assertEquals(0.0D, diagnostics.maxSnow01, 0.0D);
        assertEquals(0.0D, diagnostics.maxGraupel01, 0.0D);
        assertEquals(0.0D, diagnostics.maxReflectivityDbz, 0.0D);
        assertEquals(0.0D, diagnostics.maxSubCloudEvaporation01, 0.0D);
        assertTrue(diagnostics.maxCloud01 >= 0.0D);
        assertTrue(
            "disabled microphysics should report unavailable freezing level",
            Double.isNaN(diagnostics.meanFreezingLevelMeters));
        assertTrue(
            "disabled microphysics should report unavailable snow level",
            Double.isNaN(diagnostics.meanSnowLevelMeters));
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        assertTrue(Double.isNaN(column.freezingLevelMeters));
        assertTrue(Double.isNaN(column.snowLevelMeters));
    }

    @Test
    public void lowHydrometeorCapDoesNotTruncateCloudProxyOrPartitions() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .maxHydrometeor01(0.1D)
            .build();
        GridBackground bg = constant(22.0D, 0.8D, SurfaceType.LAND);
        AtmosphereGrid grid = grid(micro, SurfaceConfig.defaults());
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, storm());
        GridDiagnostics diagnostics = grid.diagnostics();
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        assertTrue(
            "cloud proxy should remain above low hydrometeor cap: cloud=" + diagnostics.maxCloud01,
            diagnostics.maxCloud01 > 0.1D);
        assertTrue(
            "cloud liquid partition is bounded 0..1, not by low rain cap",
            column.cloudLiquid01 >= 0.0D && column.cloudLiquid01 <= 1.0D);
        assertTrue(
            "cloud liquid partition should not be truncated to the low rain cap: liquid=" + column.cloudLiquid01,
            column.cloudLiquid01 > micro.maxHydrometeor01);
        assertTrue("rain respects low hydrometeor cap", column.rain01 <= micro.maxHydrometeor01 + 1.0E-9D);
        assertTrue("snow respects low hydrometeor cap", column.snow01 <= micro.maxHydrometeor01 + 1.0E-9D);
        assertTrue("graupel respects low hydrometeor cap", column.graupel01 <= micro.maxHydrometeor01 + 1.0E-9D);
    }

    @Test
    public void surfaceFreezeThresholdMatchesMicrophysicsFreezingLevelOverride() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .fallSpeedSnowMps(15.0D)
            .fallSpeedRainMps(30.0D)
            .build();
        SurfaceConfig surface = surfaceEnabled();
        GridBackground coolBg = constant(3.0D, 0.8D, SurfaceType.LAND);
        AtmosphereGrid grid = grid(micro, surface);
        grid.initialize(coolBg, 0.0D);
        // Set freezing threshold above the 3 C surface so precipitation routes as snow and hydrology must not melt it.
        AtmosphereGrid aboveZero = new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            surface,
            TerrainConfig.defaults(),
            MicrophysicsConfig.builder()
                .enabled(true)
                .freezingLevelC(5.0D)
                .fallSpeedSnowMps(15.0D)
                .fallSpeedRainMps(30.0D)
                .build(),
            -1024.0D,
            -1024.0D);
        aboveZero.initialize(coolBg, 0.0D);
        for (int step = 0; step < 5; step++) {
            aboveZero.advance(5.0D, 5.0D * (step + 1), 0.25D, coolBg, storm());
        }
        assertTrue(
            "snow below custom freezing threshold should accumulate without immediate melt",
            aboveZero.snowDepthAt(0.0D, 0.0D) > 0.0D);
        assertEquals(0.0D, aboveZero.surfaceRainRateAt(0.0D, 0.0D), 1.0E-9D);
    }

    @Test
    public void microphysicsSnapshotRoundTripsAndRejectsMalformedHydrometeorState() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .build();
        GridBackground bg = constant(10.0D, 0.7D, SurfaceType.VEGETATION);
        AtmosphereGrid original = grid(micro, SurfaceConfig.defaults());
        original.initialize(bg, 0.0D);
        original.advance(5.0D, 5.0D, 0.25D, bg, storm());
        AtmosphereGrid.Snapshot snapshot = original.snapshot();
        assertTrue(snapshot.rain01.length == gridConfig().pointCount());

        AtmosphereGrid restored = grid(micro, SurfaceConfig.defaults());
        restored.restore(snapshot);
        GridColumnSample expected = original.sampleColumn(0.0D, 0.0D);
        GridColumnSample actual = restored.sampleColumn(0.0D, 0.0D);
        assertEquals(expected.rain01, actual.rain01, 1.0E-12D);
        assertEquals(expected.snow01, actual.snow01, 1.0E-12D);
        assertEquals(expected.graupel01, actual.graupel01, 1.0E-12D);
        assertEquals(expected.reflectivityDbz, actual.reflectivityDbz, 1.0E-12D);
        assertEquals(expected.freezingLevelMeters, actual.freezingLevelMeters, 1.0E-12D);

        original.advance(5.0D, 10.0D, 0.5D, bg, storm());
        restored.advance(5.0D, 10.0D, 0.5D, bg, storm());
        assertEquals(
            original.sampleColumn(0.0D, 0.0D).reflectivityDbz,
            restored.sampleColumn(0.0D, 0.0D).reflectivityDbz,
            1.0E-12D);
        assertEquals(original.diagnostics().meanCloudIce01, restored.diagnostics().meanCloudIce01, 1.0E-12D);

        AtmosphereGrid.Snapshot malformed = original.snapshot();
        malformed.rain01[0] = Double.NaN;
        try {
            restored.restore(malformed);
            fail("expected non-finite hydrometeor snapshot rejection");
        } catch (IllegalArgumentException expectedException) {
            // expected
        }
    }

    @Test
    public void extremeMicrophysicsInputsStayFiniteAndBounded() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .autoconversionPerSecond(0.2D)
            .accretionPerSecond(0.5D)
            .meltingPerSecond(0.5D)
            .freezingPerSecond(0.5D)
            .rimingPerSecond(0.3D)
            .fallSpeedRainMps(30.0D)
            .fallSpeedSnowMps(15.0D)
            .fallSpeedGraupelMps(30.0D)
            .evaporationPerSecond(0.3D)
            .maxHydrometeor01(1.0D)
            .maxReflectivityDbz(75.0D)
            .build();
        GridBackground bg = constant(5.0D, 0.5D, SurfaceType.LAND);
        AtmosphereGrid grid = grid(micro, surfaceEnabled());
        grid.initialize(bg, 0.0D);
        for (int step = 0; step < 30; step++) {
            grid.advance(60.0D, 60.0D * (step + 1), 0.25D, bg, storm());
        }
        GridDiagnostics diagnostics = grid.diagnostics();
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        assertTrue(Double.isFinite(column.temperatureCelsius));
        assertTrue(Double.isFinite(column.relativeHumidity));
        assertTrue(column.rain01 >= 0.0D && column.rain01 <= micro.maxHydrometeor01 + 1.0E-9D);
        assertTrue(column.snow01 >= 0.0D && column.snow01 <= micro.maxHydrometeor01 + 1.0E-9D);
        assertTrue(column.graupel01 >= 0.0D && column.graupel01 <= micro.maxHydrometeor01 + 1.0E-9D);
        assertTrue(column.reflectivityDbz >= 0.0D && column.reflectivityDbz <= micro.maxReflectivityDbz + 1.0E-9D);
        assertTrue(column.subCloudEvaporation01 >= 0.0D && column.subCloudEvaporation01 <= micro.maxHydrometeor01);
        assertTrue(column.precipitationEfficiency01 >= 0.0D && column.precipitationEfficiency01 <= 1.0D);
        assertTrue(Double.isFinite(diagnostics.meanReflectivityDbz));
        assertTrue(diagnostics.maxRain01 <= micro.maxHydrometeor01 + 1.0E-9D);
        assertTrue(diagnostics.maxSnow01 <= micro.maxHydrometeor01 + 1.0E-9D);
    }

    @Test
    public void microphysicsProcessesScaleWithUpdateDuration() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .build();
        GridBackground bg = constant(25.0D, 0.7D, SurfaceType.LAND);
        AtmosphereGrid shortUpdate = grid(micro, SurfaceConfig.defaults());
        AtmosphereGrid longUpdate = grid(micro, SurfaceConfig.defaults());
        shortUpdate.initialize(bg, 0.0D);
        longUpdate.initialize(bg, 0.0D);
        shortUpdate.advance(1.0D, 1.0D, 0.25D, bg, storm());
        longUpdate.advance(20.0D, 20.0D, 0.25D, bg, storm());
        double shortRain = shortUpdate.sampleColumn(0.0D, 0.0D).rain01;
        double longRain = longUpdate.sampleColumn(0.0D, 0.0D).rain01;
        assertTrue(
            "longer update should accumulate more precipitation: short=" + shortRain + " long=" + longRain,
            longRain > shortRain * 2.0D);
    }
}
