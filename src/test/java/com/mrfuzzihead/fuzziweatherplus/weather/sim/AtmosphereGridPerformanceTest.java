package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;

/** Bounded budget guard for the M6.2c 32x32x8 grid plus 12 storms. */
public class AtmosphereGridPerformanceTest {

    @Test(timeout = 30000L)
    public void defaultGridWithTwelveStormsStaysInsideBoundedBudget() {
        AtmosphereGridConfig gridConfig = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(32)
            .heightCells(32)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                99L,
                new ConstantClimateSource(0.75D, 0.8D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(12)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(gridConfig)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .gridOrigin(-2048.0D, -2048.0D)
            .maxStepSeconds(1.0D)
            .build();
        for (int i = 0; i < 12; i++) {
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, -1500.0D + i * 260.0D, (i % 3 - 1) * 400.0D);
        }

        long start = System.nanoTime();
        runtime.advance(300.0D);
        runtime.flushGrid();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertEquals(
            12,
            runtime.simulation()
                .field()
                .size());
        GridDiagnostics diagnostics = runtime.grid()
            .diagnostics();
        assertTrue(diagnostics.initialized);
        assertEquals(32, diagnostics.widthCells);
        assertEquals(32, diagnostics.heightCells);
        assertEquals(8, diagnostics.levelCount);
        assertTrue("grid should have run bounded 5 s updates", diagnostics.updateCount >= 60L);
        assertTrue("300 s with a 32x32x8 grid and 12 storms took " + elapsedMs + "ms", elapsedMs < 15_000L);
        assertTrue(Double.isFinite(diagnostics.meanTemperatureC));
        assertTrue(Double.isFinite(diagnostics.maxWindMps));
        assertTrue(Double.isFinite(runtime.sample(0.0D, 0.0D).temperatureCelsius));
    }

    @Test
    public void maximumGridDimensionsRemainBounded() {
        AtmosphereGridConfig max = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(64)
            .heightCells(64)
            .cellSizeMeters(128.0D)
            .build();
        assertEquals(64 * 64 * AtmosphereGridConfig.LEVEL_COUNT, max.pointCount());
        assertTrue(max.pointCount() <= 64 * 64 * 8);
        // A 64x64 grid snapshot can be constructed and restored with bounded memory (no per-cell objects).
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                7L,
                new ConstantClimateSource(0.6D, 0.7D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(max)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .gridOrigin(-4096.0D, -4096.0D)
            .build();
        runtime.advance(5.0D);
        AtmosphericSnapshot snapshot = runtime.snapshot();
        assertTrue(snapshot.grid != null);
        assertEquals(64 * 64 * AtmosphereGridConfig.LEVEL_COUNT, snapshot.grid.temperatureC.length);
        AtmosphericRuntime restored = AtmosphericRuntime
            .builder(
                7L,
                new ConstantClimateSource(0.6D, 0.7D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(max)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .gridOrigin(-4096.0D, -4096.0D)
            .build();
        restored.restore(snapshot);
        assertEquals(
            runtime.sample(0.0D, 0.0D).temperatureCelsius,
            restored.sample(0.0D, 0.0D).temperatureCelsius,
            1.0E-12D);
    }

    @Test(timeout = 30000L)
    public void surfaceAndTerrainGridWithTwelveStormsStaysInsideBoundedBudget() {
        AtmosphereGridConfig gridConfig = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(32)
            .heightCells(32)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                99L,
                new ConstantClimateSource(0.75D, 0.8D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(12)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(gridConfig)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .surfaceConfig(
                SurfaceConfig.builder()
                    .enabled(true)
                    .build())
            .terrainConfig(
                TerrainConfig.builder()
                    .enabled(true)
                    .build())
            .gridOrigin(-2048.0D, -2048.0D)
            .maxStepSeconds(1.0D)
            .build();
        for (int i = 0; i < 12; i++) {
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, -1400.0D + i * 250.0D, (i % 3 - 1) * 350.0D);
        }
        long start = System.nanoTime();
        runtime.advance(300.0D);
        runtime.flushGrid();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        GridDiagnostics diagnostics = runtime.grid()
            .diagnostics();
        assertTrue(diagnostics.surfaceEnabled);
        assertTrue(diagnostics.terrainEnabled);
        assertTrue(diagnostics.updateCount >= 60L);
        assertTrue("surface/terrain grid 300 s took " + elapsedMs + "ms", elapsedMs < 20_000L);
        assertTrue(Double.isFinite(diagnostics.meanTemperatureC));
        assertTrue(Double.isFinite(diagnostics.meanNetRadiationWm2));
    }

    @Test(timeout = 30000L)
    public void microphysicsGridWithTwelveStormsStaysInsideBoundedBudget() {
        AtmosphereGridConfig gridConfig = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(32)
            .heightCells(32)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                99L,
                new ConstantClimateSource(0.75D, 0.8D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(12)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(gridConfig)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .surfaceConfig(
                SurfaceConfig.builder()
                    .enabled(true)
                    .build())
            .microphysicsConfig(
                MicrophysicsConfig.builder()
                    .enabled(true)
                    .build())
            .gridOrigin(-2048.0D, -2048.0D)
            .maxStepSeconds(1.0D)
            .build();
        for (int i = 0; i < 12; i++) {
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, -1400.0D + i * 250.0D, (i % 3 - 1) * 350.0D);
        }
        long start = System.nanoTime();
        runtime.advance(300.0D);
        runtime.flushGrid();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        GridDiagnostics diagnostics = runtime.grid()
            .diagnostics();
        assertTrue(diagnostics.microphysicsEnabled);
        assertTrue(diagnostics.updateCount >= 60L);
        assertTrue("microphysics grid 300 s took " + elapsedMs + "ms", elapsedMs < 20_000L);
        assertTrue(Double.isFinite(diagnostics.maxRain01));
        assertTrue(Double.isFinite(diagnostics.meanReflectivityDbz));
    }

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
}
