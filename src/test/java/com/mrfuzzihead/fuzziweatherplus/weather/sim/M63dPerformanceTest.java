package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;

/** Bounded performance guard for M6.3d regimes, ocean memory and hydrology. */
public class M63dPerformanceTest {

    @Test(timeout = 30000L)
    public void regimesOceanHydrologyGridStayInsideBoundedBudget() {
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                2026L,
                new ConstantClimateSource(0.75D, 0.85D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 3.0D, 14.0D),
                SimulationConfig.builder()
                    .autoSpawn(true)
                    .maxStorms(8)
                    .spawnIntervalSeconds(30.0D)
                    .initialSpawnDelaySeconds(0.0D)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(16)
                    .heightCells(16)
                    .cellSizeMeters(128.0D)
                    .updateIntervalSeconds(5.0D)
                    .build())
            .surfaceConfig(
                SurfaceConfig.builder()
                    .enabled(true)
                    .latitudeDegrees(35.0D)
                    .fieldCapacity01(0.5D)
                    .build())
            .microphysicsConfig(
                MicrophysicsConfig.builder()
                    .enabled(true)
                    .build())
            .surfaceProvider(new GridSurfaceProvider() {

                @Override
                public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
                    com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample sample) {
                    if (x < 0.0D) return new GridSurfaceProperties(64.0D, SurfaceType.WATER, 0.0D);
                    return new GridSurfaceProperties(64.0D + z * 0.01D, SurfaceType.VEGETATION, 0.7D);
                }
            })
            .climateRegimeConfig(
                ClimateRegimeConfig.builder()
                    .enabled(true)
                    .build())
            .oceanMemoryConfig(
                OceanMemoryConfig.builder()
                    .enabled(true)
                    .build())
            .hydrologyConfig(
                HydrologyConfig.builder()
                    .enabled(true)
                    .build())
            .gridOrigin(-1024.0D, -1024.0D)
            .maxStepSeconds(1.0D)
            .build();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 50.0D, 50.0D);
        long start = System.nanoTime();
        for (int i = 0; i < 120; i++) {
            runtime.advance(1.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        }
        runtime.flushGrid();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertTrue("120 s regime/ocean/hydrology runtime took " + elapsedMs + "ms", elapsedMs < 15_000L);
        assertTrue(
            runtime.climateRegimeModel()
                .initialized());
        assertTrue(
            runtime.grid()
                .diagnostics().oceanMemoryEnabled);
        assertTrue(
            runtime.grid()
                .diagnostics().hydrologyEnabled);
        assertTrue(
            Double.isFinite(
                runtime.grid()
                    .diagnostics().meanSstAnomalyC));
        assertTrue(
            Double.isFinite(
                runtime.grid()
                    .diagnostics().meanRunoff01));
        assertTrue(
            runtime.grid()
                .diagnostics().maxFloodStorage01 >= 0.0D);
    }
}
