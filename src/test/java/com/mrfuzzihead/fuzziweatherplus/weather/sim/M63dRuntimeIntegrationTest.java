package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonTracker;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;

public class M63dRuntimeIntegrationTest {

    private static final GridSurfaceProvider COAST = new GridSurfaceProvider() {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds, ClimateSample sample) {
            if (x < 0.0D) return new GridSurfaceProperties(64.0D, SurfaceType.WATER, 0.0D);
            return new GridSurfaceProperties(64.0D + (z / 1000.0D) * 10.0D, SurfaceType.VEGETATION, 0.7D);
        }
    };

    private static AtmosphericRuntime runtime(boolean enabled) {
        return AtmosphericRuntime
            .builder(
                4242L,
                new ConstantClimateSource(0.75D, 0.85D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 3.0D, 14.0D),
                SimulationConfig.builder()
                    .autoSpawn(true)
                    .maxStorms(4)
                    .spawnIntervalSeconds(30.0D)
                    .initialSpawnDelaySeconds(0.0D)
                    .maxStepSeconds(1.0D)
                    .supercellDynamicsEnabled(true)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(8)
                    .heightCells(8)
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
            .surfaceProvider(COAST)
            .climateRegimeConfig(
                ClimateRegimeConfig.builder()
                    .enabled(enabled)
                    .regimeRelaxationSeconds(600.0D)
                    .wetDryMemoryTauSeconds(3600.0D)
                    .build())
            .oceanMemoryConfig(
                OceanMemoryConfig.builder()
                    .enabled(enabled)
                    .sstRelaxPerHour(0.5D)
                    .recyclingGain(0.7D)
                    .recyclingDistanceMeters(512.0D)
                    .recyclingMoisturePerSecond(0.005D)
                    .build())
            .hydrologyConfig(
                HydrologyConfig.builder()
                    .enabled(enabled)
                    .runoffFraction(0.7D)
                    .lateralTransportPerHour(1.0D)
                    .riverRoutingGain(1.0D)
                    .floodThreshold01(0.1D)
                    .build())
            .gridOrigin(-512.0D, -512.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void enabledRuntimeExposesBoundedSeasonsRegimesOceanAndHydrologyDiagnostics() {
        AtmosphericRuntime runtime = runtime(true);
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 100.0D, 100.0D);
        runtime.advance(60.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        runtime.flushGrid();
        SeasonTracker.SeasonState state = runtime.seasonState();
        assertTrue(state.seasonName != null && !state.seasonName.isEmpty());
        assertTrue(state.seasonIndex >= 0 && state.seasonIndex <= 3);
        assertTrue(state.seasonProgress01 >= 0.0D && state.seasonProgress01 <= 1.0D);
        assertTrue(state.hemisphere.equals("NORTHERN") || state.hemisphere.equals("SOUTHERN"));
        assertTrue(
            runtime.seasonTracker()
                .snapshot(state.worldTimeTicks)
                .seasonName()
                .equals(state.seasonName));

        assertTrue(
            runtime.climateRegimeModel()
                .initialized());
        assertTrue(runtime.climateRegimeEnvelope().timeSeconds > 0.0D);
        assertTrue(
            runtime.climateRegimeEnvelope().ensoIndex >= -1.0D && runtime.climateRegimeEnvelope().ensoIndex <= 1.0D);
        assertTrue(
            runtime.climateRegimeEnvelope().naoIndex >= -1.0D && runtime.climateRegimeEnvelope().naoIndex <= 1.0D);
        assertTrue(
            runtime.climateRegimeEnvelope().monsoonIndex >= 0.0D
                && runtime.climateRegimeEnvelope().monsoonIndex <= 1.0D);
        assertTrue(
            runtime.climateRegimeEnvelope().blocking01 >= 0.0D && runtime.climateRegimeEnvelope().blocking01 <= 1.0D);
        assertTrue(
            runtime.climateRegimeEnvelope().stormFrequencyMultiplier >= 0.25D
                && runtime.climateRegimeEnvelope().stormFrequencyMultiplier <= 2.0D);
        assertEquals(
            runtime.climateRegimeEnvelope().stormFrequencyMultiplier,
            runtime.simulation()
                .climateRegimeStormFrequencyMultiplier(),
            1.0E-12D);
        assertTrue(
            runtime.simulation()
                .climateRegimeMotionActive());
        assertTrue(
            runtime.grid()
                .diagnostics().regimeEnsoIndex == runtime.grid()
                    .lastRegimeEnsoIndex());
        assertTrue(
            runtime.grid()
                .diagnostics().oceanMemoryEnabled);
        assertTrue(
            runtime.grid()
                .diagnostics().hydrologyEnabled);
        assertTrue(
            runtime.grid()
                .diagnostics().maxAbsSstAnomalyC >= 0.0D);
        assertTrue(
            runtime.grid()
                .diagnostics().maxOceanCurrentMps >= 0.0D);
        assertTrue(
            runtime.grid()
                .diagnostics().maxLandOceanRecycling01 >= 0.0D);
        assertTrue(
            runtime.grid()
                .diagnostics().maxRunoff01 >= 0.0D);
        assertTrue(
            runtime.grid()
                .diagnostics().maxRiverFlow01 >= 0.0D);
        for (double v : new double[] { runtime.grid()
            .diagnostics().meanRunoff01,
            runtime.grid()
                .diagnostics().maxFloodStorage01,
            runtime.grid()
                .diagnostics().meanWetDryMemory01,
            runtime.grid()
                .diagnostics().maxWetSpellSeconds,
            runtime.grid()
                .diagnostics().oceanRecycledMoistureTotal01 }) {
            assertTrue(Double.isFinite(v));
        }

        AtmosphericSnapshot snapshot = runtime.snapshot();
        AtmosphericRuntime restored = runtime(true);
        restored.restore(snapshot);
        assertEquals(runtime.seasonState().seasonName, restored.seasonState().seasonName);
        assertEquals(runtime.climateRegimeEnvelope().ensoIndex, restored.climateRegimeEnvelope().ensoIndex, 1.0E-12D);
        assertEquals(
            runtime.climateRegimeEnvelope().wetSpellSeconds,
            restored.climateRegimeEnvelope().wetSpellSeconds,
            1.0E-12D);
        assertEquals(
            runtime.grid()
                .maxAbsSstAnomalyC(),
            restored.grid()
                .maxAbsSstAnomalyC(),
            1.0E-12D);
        assertEquals(
            runtime.grid()
                .maxRunoff01(),
            restored.grid()
                .maxRunoff01(),
            1.0E-12D);
    }

    @Test
    public void disabledRuntimePreservesNeutralRegimeAndZeroOceanHydrologyState() {
        AtmosphericRuntime runtime = runtime(false);
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 100.0D, 100.0D);
        runtime.advance(30.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        runtime.flushGrid();
        assertFalse(
            runtime.climateRegimeModel()
                .initialized());
        assertEquals(1.0D, runtime.climateRegimeEnvelope().stormFrequencyMultiplier, 0.0D);
        assertEquals(0.0D, runtime.climateRegimeEnvelope().ensoIndex, 0.0D);
        assertEquals(
            1.0D,
            runtime.simulation()
                .climateRegimeStormFrequencyMultiplier(),
            0.0D);
        assertFalse(
            runtime.simulation()
                .climateRegimeMotionActive());
        assertEquals(
            0.0D,
            runtime.grid()
                .maxAbsSstAnomalyC(),
            0.0D);
        assertEquals(
            0.0D,
            runtime.grid()
                .maxLandOceanRecycling01(),
            0.0D);
        assertEquals(
            0.0D,
            runtime.grid()
                .maxRunoff01(),
            0.0D);
        assertEquals(
            0.0D,
            runtime.grid()
                .maxRiverFlow01(),
            0.0D);
        assertFalse(
            runtime.grid()
                .diagnostics().oceanMemoryEnabled);
        assertFalse(
            runtime.grid()
                .diagnostics().hydrologyEnabled);
    }
}
