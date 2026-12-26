package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

public class MicrophysicsRuntimeTest {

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

    private static AtmosphericRuntime runtime(MicrophysicsConfig micro) {
        return AtmosphericRuntime
            .builder(
                42L,
                new ConstantClimateSource(0.85D, 0.82D, 64.0D),
                CLIMATE,
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(16)
                    .heightCells(16)
                    .cellSizeMeters(128.0D)
                    .updateIntervalSeconds(5.0D)
                    .build())
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .surfaceConfig(
                SurfaceConfig.builder()
                    .enabled(true)
                    .build())
            .microphysicsConfig(micro)
            .gridOrigin(-1024.0D, -1024.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void runtimeRunsMicrophysicsWithStormFeedbackAndSnapshotRoundTrip() {
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .build();
        AtmosphericRuntime original = runtime(micro);
        assertTrue(original.microphysicsConfig().enabled);
        original.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        original.advance(10.0D);
        original.flushGrid();
        GridDiagnostics diagnostics = original.grid()
            .diagnostics();
        assertTrue(diagnostics.microphysicsEnabled);
        assertTrue(diagnostics.maxRain01 > 0.0D);
        assertTrue(diagnostics.maxReflectivityDbz > 0.0D);
        assertTrue(Double.isFinite(diagnostics.meanFreezingLevelMeters));
        assertTrue(diagnostics.meanPrecipitationEfficiency01 >= 0.0D);
        assertTrue(diagnostics.meanPrecipitationEfficiency01 <= 1.0D);

        AtmosphericSnapshot snapshot = original.snapshot();
        assertTrue(snapshot.grid != null);
        AssertMicro: assertTrue(snapshot.grid.rain01.length == 16 * 16 * AtmosphereGridConfig.LEVEL_COUNT);
        AtmosphericRuntime restored = runtime(micro);
        restored.restore(snapshot);
        assertEquals(
            original.grid()
                .reflectivityAt(0.0D, 0.0D),
            restored.grid()
                .reflectivityAt(0.0D, 0.0D),
            1.0E-12D);
        original.advance(10.0D);
        restored.advance(10.0D);
        original.flushGrid();
        restored.flushGrid();
        assertEquals(
            original.grid()
                .diagnostics().meanReflectivityDbz,
            restored.grid()
                .diagnostics().meanReflectivityDbz,
            1.0E-9D);
        assertEquals(
            original.sample(0.0D, 0.0D).temperatureCelsius,
            restored.sample(0.0D, 0.0D).temperatureCelsius,
            1.0E-9D);
    }

    @Test
    public void defaultDisabledMicrophysicsPreservesLegacyRuntimeBehavior() {
        AtmosphericRuntime legacy = runtime(MicrophysicsConfig.defaults());
        assertFalse(legacy.microphysicsConfig().enabled);
        legacy.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        legacy.advance(10.0D);
        legacy.flushGrid();
        GridDiagnostics diagnostics = legacy.grid()
            .diagnostics();
        assertFalse(diagnostics.microphysicsEnabled);
        assertEquals(0.0D, diagnostics.maxRain01, 0.0D);
        assertEquals(0.0D, diagnostics.maxReflectivityDbz, 0.0D);
        assertTrue(Double.isFinite(legacy.sample(0.0D, 0.0D).temperatureCelsius));
    }
}
