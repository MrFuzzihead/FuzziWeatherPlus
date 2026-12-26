package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;

public class SurfaceTerrainRuntimeTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);

    private static WindSource zeroWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static AtmosphereGridConfig gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
    }

    private static GridSurfaceProvider slopeProvider() {
        return new GridSurfaceProvider() {

            @Override
            public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
                ClimateSample backgroundSample) {
                double elevation = Math.max(0.0D, Math.min(1200.0D, (x + 1024.0D) * 1200.0D / 2048.0D));
                SurfaceType type = x > 512.0D ? SurfaceType.WATER
                    : x > 0.0D ? SurfaceType.VEGETATION : SurfaceType.LAND;
                return new GridSurfaceProperties(elevation, type, type == SurfaceType.VEGETATION ? 0.7D : 0.1D);
            }
        };
    }

    private static AtmosphericRuntime runtime(SurfaceConfig surface, TerrainConfig terrain) {
        return AtmosphericRuntime
            .builder(
                42L,
                new ConstantClimateSource(0.8D, 0.8D, 64.0D),
                CLIMATE,
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(gridConfig())
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .surfaceConfig(surface)
            .terrainConfig(terrain)
            .surfaceProvider(slopeProvider())
            .gridOrigin(-1024.0D, -1024.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void runtimeExposesSurfaceAndTerrainConfigAndAuthoritativeSamples() {
        SurfaceConfig surface = SurfaceConfig.builder()
            .enabled(true)
            .build();
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .build();
        AtmosphericRuntime runtime = runtime(surface, terrain);
        assertTrue(runtime.surfaceConfig().enabled);
        assertTrue(runtime.terrainConfig().enabled);
        runtime.advance(10.0D);
        runtime.flushGrid();
        GridDiagnostics diagnostics = runtime.grid()
            .diagnostics();
        assertTrue(diagnostics.surfaceEnabled);
        assertTrue(diagnostics.terrainEnabled);
        assertTrue(diagnostics.maxOrographicLift01 >= 0.0D);
        assertTrue(Double.isFinite(diagnostics.meanSurfaceMoisture01));
        assertTrue(
            diagnostics.landCellCount + diagnostics.vegetationCellCount
                + diagnostics.waterCellCount
                + diagnostics.iceCellCount == diagnostics.widthCells * diagnostics.heightCells);
        assertTrue(diagnostics.vegetationCellCount > 0);
        assertTrue(diagnostics.waterCellCount > 0);
        ClimateSample low = runtime.sample(-512.0D, 0.0D);
        ClimateSample high = runtime.sample(256.0D, 0.0D);
        assertTrue(high.elevationMeters > low.elevationMeters + 200.0D);
        assertTrue(high.temperatureCelsius < low.temperatureCelsius);
        assertTrue(Double.isFinite(high.pressureHpa));
    }

    @Test
    public void disabledSurfaceAndTerrainConfigsPreserveLegacyOutputs() {
        AtmosphericRuntime legacy = runtime(SurfaceConfig.defaults(), TerrainConfig.defaults());
        assertFalse(legacy.surfaceConfig().enabled);
        assertFalse(legacy.terrainConfig().enabled);
        legacy.advance(10.0D);
        legacy.flushGrid();
        GridDiagnostics diagnostics = legacy.grid()
            .diagnostics();
        assertFalse(diagnostics.surfaceEnabled);
        assertFalse(diagnostics.terrainEnabled);
        assertEquals(0.0D, legacy.surfaceConfig().thermalResponseCPerHourPerWm2 - 0.01D, 0.0D);
        assertTrue(Double.isFinite(legacy.sample(0.0D, 0.0D).temperatureCelsius));
        // Disabled terrain must ignore the provider elevation and keep the legacy background elevation (64 m).
        assertEquals(64.0D, legacy.sample(-512.0D, 0.0D).elevationMeters, 1.0E-9D);
        assertEquals(64.0D, legacy.sample(256.0D, 0.0D).elevationMeters, 1.0E-9D);
        // Disabled surface physics must keep neutral LAND state unless surface physics is enabled.
        assertEquals(
            com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType.LAND,
            legacy.grid()
                .surfaceTypeAt(600.0D, 0.0D));
        assertEquals(
            0.0D,
            legacy.grid()
                .snowDepthAt(0.0D, 0.0D),
            1.0E-12D);
        assertEquals(
            0.5D,
            legacy.grid()
                .surfaceMoistureAt(0.0D, 0.0D),
            1.0E-12D);
    }

    @Test
    public void runtimeSnapshotRoundTripPreservesSurfaceTerrainAndSnowState() {
        SurfaceConfig surface = SurfaceConfig.builder()
            .enabled(true)
            .snowGainMetersPerSecond(0.01D)
            .build();
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .build();
        AtmosphericRuntime original = runtime(surface, terrain);
        original.advance(10.0D);
        original.flushGrid();
        AtmosphericSnapshot snapshot = original.snapshot();
        assertTrue(snapshot.grid != null);
        assertTrue(snapshot.grid.snowDepthMeters.length == 16 * 16);

        AtmosphericRuntime restored = runtime(surface, terrain);
        restored.restore(snapshot);
        assertEquals(
            original.sample(0.0D, 0.0D).temperatureCelsius,
            restored.sample(0.0D, 0.0D).temperatureCelsius,
            1.0E-12D);
        assertEquals(
            original.grid()
                .snowDepthAt(0.0D, 0.0D),
            restored.grid()
                .snowDepthAt(0.0D, 0.0D),
            1.0E-12D);
        assertEquals(
            original.grid()
                .surfaceTypeAt(600.0D, 0.0D),
            restored.grid()
                .surfaceTypeAt(600.0D, 0.0D));

        original.advance(10.0D);
        restored.advance(10.0D);
        original.flushGrid();
        restored.flushGrid();
        assertEquals(
            original.grid()
                .diagnostics().meanTemperatureC,
            restored.grid()
                .diagnostics().meanTemperatureC,
            1.0E-9D);
        assertEquals(
            original.grid()
                .diagnostics().meanSurfaceMoisture01,
            restored.grid()
                .diagnostics().meanSurfaceMoisture01,
            1.0E-9D);
        assertEquals(
            original.grid()
                .diagnostics().maxOrographicLift01,
            restored.grid()
                .diagnostics().maxOrographicLift01,
            1.0E-9D);
    }
}
