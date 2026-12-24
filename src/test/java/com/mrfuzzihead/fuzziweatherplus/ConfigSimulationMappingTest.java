package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;

public class ConfigSimulationMappingTest {

    @Test
    public void simulationRuntimeIsEnabledByDefault() {
        org.junit.Assert.assertTrue(Config.enableSimulationRuntime);
    }

    @Test
    public void climateModeDefaultsToSimulation() {
        assertEquals(ClimateMode.SIMULATION, Config.climateMode());
    }

    @Test
    public void climateModeParsesSimpleAndFallsBackToSimulation() {
        String oldMode = Config.climateMode;
        try {
            Config.climateMode = Config.CLIMATE_MODE_SIMPLE;
            assertEquals(ClimateMode.SIMPLE, Config.climateMode());

            Config.climateMode = "not-a-mode";
            assertEquals(ClimateMode.SIMULATION, Config.climateMode());

            Config.climateMode = null;
            assertEquals(ClimateMode.SIMULATION, Config.climateMode());
        } finally {
            Config.climateMode = oldMode;
        }
    }

    @Test
    public void forgeValuesMapIntoClimateConfig() {
        double oldMin = Config.climateMinTemperatureCelsius;
        double oldMax = Config.climateMaxTemperatureCelsius;
        double oldDiurnal = Config.climateDiurnalAmplitudeCelsius;
        double oldHumidity = Config.climateSeasonHumidityAmplitude;
        boolean oldSouthern = Config.climateSouthernHemisphere;
        try {
            Config.climateMinTemperatureCelsius = -10.0D;
            Config.climateMaxTemperatureCelsius = 30.0D;
            Config.climateDiurnalAmplitudeCelsius = 2.0D;
            Config.climateSeasonHumidityAmplitude = 0.2D;
            Config.climateSouthernHemisphere = true;

            ClimateConfig config = Config.climateConfig();

            assertEquals(-10.0D, config.minTemperatureCelsius(), 0.0D);
            assertEquals(30.0D, config.maxTemperatureCelsius(), 0.0D);
            assertEquals(2.0D, config.diurnalAmplitudeCelsius(), 0.0D);
            assertEquals(0.2D, config.seasonHumidityAmplitude(), 0.0D);
            assertTrue(config.southernHemisphere());
        } finally {
            Config.climateMinTemperatureCelsius = oldMin;
            Config.climateMaxTemperatureCelsius = oldMax;
            Config.climateDiurnalAmplitudeCelsius = oldDiurnal;
            Config.climateSeasonHumidityAmplitude = oldHumidity;
            Config.climateSouthernHemisphere = oldSouthern;
        }
    }

    @Test
    public void forgeValuesMapIntoSimulationConfig() {
        boolean oldAuto = Config.simAutoSpawn;
        int oldMax = Config.simMaxStorms;
        double oldRadius = Config.simSpawnRadiusBlocks;
        try {
            Config.simAutoSpawn = false;
            Config.simMaxStorms = 3;
            Config.simSpawnRadiusBlocks = 1234.0D;

            SimulationConfig config = Config.simulationConfig();

            assertEquals(false, config.autoSpawn());
            assertEquals(3, config.maxStorms());
            assertEquals(1234.0D, config.spawnRadiusBlocks(), 0.0D);
        } finally {
            Config.simAutoSpawn = oldAuto;
            Config.simMaxStorms = oldMax;
            Config.simSpawnRadiusBlocks = oldRadius;
        }
    }

    @Test
    public void simulationConfigDefaultsIncludeTheSupercellEnvelope() {
        SimulationConfig defaults = SimulationConfig.defaults();
        assertSupercellDefaults(defaults);
    }

    @Test
    public void forgeValuesMapIntoSupercellSimulationConfig() {
        boolean oldEnabled = Config.simSupercellDynamicsEnabled;
        double oldRefresh = Config.simKinematicsRefreshSeconds;
        double oldDeviation = Config.simBunkersDeviationMps;
        double oldMaxRadius = Config.simMaxMesocycloneRadiusMeters;
        int oldMaxGeneration = Config.simMaxSplitGeneration;
        double oldCooldown = Config.simSplitCooldownSeconds;
        int oldMaxSplits = Config.simMaxSplitsPerStorm;
        double oldMargin = Config.simSplitSeparationMarginBlocks;
        try {
            Config.simSupercellDynamicsEnabled = false;
            Config.simKinematicsRefreshSeconds = 12.5D;
            Config.simBunkersDeviationMps = 9.25D;
            Config.simMaxMesocycloneRadiusMeters = 420.0D;
            Config.simMaxSplitGeneration = 2;
            Config.simSplitCooldownSeconds = 45.0D;
            Config.simMaxSplitsPerStorm = 3;
            Config.simSplitSeparationMarginBlocks = 48.0D;

            SimulationConfig config = Config.simulationConfig();

            assertFalse(config.supercellDynamicsEnabled());
            assertEquals(12.5D, config.kinematicsRefreshSeconds(), 0.0D);
            assertEquals(9.25D, config.bunkersDeviationMps(), 0.0D);
            assertEquals(420.0D, config.maxMesocycloneRadiusMeters(), 0.0D);
            assertEquals(2, config.maxSplitGeneration());
            assertEquals(45.0D, config.splitCooldownSeconds(), 0.0D);
            assertEquals(3, config.maxSplitsPerStorm());
            assertEquals(48.0D, config.splitSeparationMarginBlocks(), 0.0D);
        } finally {
            Config.simSupercellDynamicsEnabled = oldEnabled;
            Config.simKinematicsRefreshSeconds = oldRefresh;
            Config.simBunkersDeviationMps = oldDeviation;
            Config.simMaxMesocycloneRadiusMeters = oldMaxRadius;
            Config.simMaxSplitGeneration = oldMaxGeneration;
            Config.simSplitCooldownSeconds = oldCooldown;
            Config.simMaxSplitsPerStorm = oldMaxSplits;
            Config.simSplitSeparationMarginBlocks = oldMargin;
        }
    }

    @Test
    public void invalidSupercellConfigFallsBackToDefaults() {
        double oldRefresh = Config.simKinematicsRefreshSeconds;
        int oldMaxGeneration = Config.simMaxSplitGeneration;
        double oldMargin = Config.simSplitSeparationMarginBlocks;
        try {
            Config.simKinematicsRefreshSeconds = 0.0D;
            assertSupercellDefaults(Config.simulationConfig());

            Config.simKinematicsRefreshSeconds = oldRefresh;
            Config.simMaxSplitGeneration = 9;
            assertSupercellDefaults(Config.simulationConfig());

            Config.simMaxSplitGeneration = oldMaxGeneration;
            Config.simSplitSeparationMarginBlocks = 4.0D;
            assertSupercellDefaults(Config.simulationConfig());
        } finally {
            Config.simKinematicsRefreshSeconds = oldRefresh;
            Config.simMaxSplitGeneration = oldMaxGeneration;
            Config.simSplitSeparationMarginBlocks = oldMargin;
        }
    }

    @Test
    public void supercellBuilderValidatesDocumentedRanges() {
        SimulationConfig edges = SimulationConfig.builder()
            .supercellDynamicsEnabled(false)
            .kinematicsRefreshSeconds(0.05D)
            .bunkersDeviationMps(15.0D)
            .maxMesocycloneRadiusMeters(1500.0D)
            .maxSplitGeneration(4)
            .splitCooldownSeconds(3600.0D)
            .maxSplitsPerStorm(4)
            .splitSeparationMarginBlocks(256.0D)
            .build();
        assertFalse(edges.supercellDynamicsEnabled());
        assertEquals(0.05D, edges.kinematicsRefreshSeconds(), 0.0D);
        assertEquals(15.0D, edges.bunkersDeviationMps(), 0.0D);
        assertEquals(1500.0D, edges.maxMesocycloneRadiusMeters(), 0.0D);
        assertEquals(4, edges.maxSplitGeneration());
        assertEquals(3600.0D, edges.splitCooldownSeconds(), 0.0D);
        assertEquals(4, edges.maxSplitsPerStorm());
        assertEquals(256.0D, edges.splitSeparationMarginBlocks(), 0.0D);

        assertRejected(
            "kinematicsRefreshSeconds below minimum",
            SimulationConfig.builder()
                .kinematicsRefreshSeconds(0.049D));
        assertRejected(
            "kinematicsRefreshSeconds above maximum",
            SimulationConfig.builder()
                .kinematicsRefreshSeconds(60.1D));
        assertRejected(
            "bunkersDeviationMps below minimum",
            SimulationConfig.builder()
                .bunkersDeviationMps(-0.1D));
        assertRejected(
            "bunkersDeviationMps above maximum",
            SimulationConfig.builder()
                .bunkersDeviationMps(15.1D));
        assertRejected(
            "maxMesocycloneRadiusMeters below minimum",
            SimulationConfig.builder()
                .maxMesocycloneRadiusMeters(79.9D));
        assertRejected(
            "maxMesocycloneRadiusMeters above maximum",
            SimulationConfig.builder()
                .maxMesocycloneRadiusMeters(1500.1D));
        assertRejected(
            "maxSplitGeneration below minimum",
            SimulationConfig.builder()
                .maxSplitGeneration(-1));
        assertRejected(
            "maxSplitGeneration above maximum",
            SimulationConfig.builder()
                .maxSplitGeneration(5));
        assertRejected(
            "splitCooldownSeconds below minimum",
            SimulationConfig.builder()
                .splitCooldownSeconds(-0.1D));
        assertRejected(
            "splitCooldownSeconds above maximum",
            SimulationConfig.builder()
                .splitCooldownSeconds(3600.1D));
        assertRejected(
            "maxSplitsPerStorm below minimum",
            SimulationConfig.builder()
                .maxSplitsPerStorm(-1));
        assertRejected(
            "maxSplitsPerStorm above maximum",
            SimulationConfig.builder()
                .maxSplitsPerStorm(5));
        assertRejected(
            "splitSeparationMarginBlocks below minimum",
            SimulationConfig.builder()
                .splitSeparationMarginBlocks(7.9D));
        assertRejected(
            "splitSeparationMarginBlocks above maximum",
            SimulationConfig.builder()
                .splitSeparationMarginBlocks(256.1D));
    }

    private static void assertSupercellDefaults(SimulationConfig config) {
        assertTrue(config.supercellDynamicsEnabled());
        assertEquals(5.0D, config.kinematicsRefreshSeconds(), 0.0D);
        assertEquals(7.5D, config.bunkersDeviationMps(), 0.0D);
        assertEquals(600.0D, config.maxMesocycloneRadiusMeters(), 0.0D);
        assertEquals(1, config.maxSplitGeneration());
        assertEquals(120.0D, config.splitCooldownSeconds(), 0.0D);
        assertEquals(1, config.maxSplitsPerStorm());
        assertEquals(32.0D, config.splitSeparationMarginBlocks(), 0.0D);
    }

    private static void assertRejected(String message, SimulationConfig.Builder builder) {
        try {
            builder.build();
            fail(message);
        } catch (IllegalArgumentException expected) {
            // Expected validation failure.
        }
    }
}
