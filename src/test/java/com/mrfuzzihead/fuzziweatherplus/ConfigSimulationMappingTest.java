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

    @Test
    public void simulationConfigDefaultsIncludeTheTornadoEnvelope() {
        assertTornadoDefaults(SimulationConfig.defaults());
    }

    @Test
    public void forgeValuesMapIntoTornadoSimulationConfig() {
        boolean oldEnabled = Config.simTornadoesEnabled;
        double oldGenesis = Config.simTornadoGenesisForcingThreshold;
        double oldMaintain = Config.simTornadoMaintainForcingThreshold;
        double oldDecay = Config.simTornadoDecayForcingThreshold;
        double oldDwell = Config.simTornadoGenesisDwellSeconds;
        double oldCooldown = Config.simTornadoGenesisCooldownSeconds;
        double oldSrh = Config.simTornadoMinSrh0to1;
        double oldShear = Config.simTornadoMinBulkShearMps;
        double oldRotation = Config.simTornadoMinRotation;
        double oldRfd = Config.simTornadoMinRfd;
        double oldMoisture = Config.simTornadoMinMoisture;
        int oldMaxActive = Config.simTornadoMaxActivePerSupercell;
        int oldMaxPerStorm = Config.simTornadoMaxPerStorm;
        double oldLifetime = Config.simTornadoMaxLifetimeSeconds;
        double oldRadius = Config.simTornadoMaxRadiusMeters;
        double oldSpeed = Config.simTornadoMaxSpeedBlocksPerSecond;
        try {
            Config.simTornadoesEnabled = false;
            Config.simTornadoGenesisForcingThreshold = 0.61D;
            Config.simTornadoMaintainForcingThreshold = 0.44D;
            Config.simTornadoDecayForcingThreshold = 0.25D;
            Config.simTornadoGenesisDwellSeconds = 75.0D;
            Config.simTornadoGenesisCooldownSeconds = 240.0D;
            Config.simTornadoMinSrh0to1 = 90.0D;
            Config.simTornadoMinBulkShearMps = 18.0D;
            Config.simTornadoMinRotation = 0.62D;
            Config.simTornadoMinRfd = 0.24D;
            Config.simTornadoMinMoisture = 0.38D;
            Config.simTornadoMaxActivePerSupercell = 2;
            Config.simTornadoMaxPerStorm = 4;
            Config.simTornadoMaxLifetimeSeconds = 900.0D;
            Config.simTornadoMaxRadiusMeters = 150.0D;
            Config.simTornadoMaxSpeedBlocksPerSecond = 8.0D;

            SimulationConfig config = Config.simulationConfig();

            assertFalse(config.tornadoesEnabled());
            assertEquals(0.61D, config.tornadoGenesisForcingThreshold(), 0.0D);
            assertEquals(0.44D, config.tornadoMaintainForcingThreshold(), 0.0D);
            assertEquals(0.25D, config.tornadoDecayForcingThreshold(), 0.0D);
            assertEquals(75.0D, config.tornadoGenesisDwellSeconds(), 0.0D);
            assertEquals(240.0D, config.tornadoGenesisCooldownSeconds(), 0.0D);
            assertEquals(90.0D, config.tornadoMinSrh0to1(), 0.0D);
            assertEquals(18.0D, config.tornadoMinBulkShearMps(), 0.0D);
            assertEquals(0.62D, config.tornadoMinRotation(), 0.0D);
            assertEquals(0.24D, config.tornadoMinRfd(), 0.0D);
            assertEquals(0.38D, config.tornadoMinMoisture(), 0.0D);
            assertEquals(2, config.tornadoMaxActivePerSupercell());
            assertEquals(4, config.tornadoMaxPerStorm());
            assertEquals(900.0D, config.tornadoMaxLifetimeSeconds(), 0.0D);
            assertEquals(150.0D, config.tornadoMaxRadiusMeters(), 0.0D);
            assertEquals(8.0D, config.tornadoMaxSpeedBlocksPerSecond(), 0.0D);
        } finally {
            Config.simTornadoesEnabled = oldEnabled;
            Config.simTornadoGenesisForcingThreshold = oldGenesis;
            Config.simTornadoMaintainForcingThreshold = oldMaintain;
            Config.simTornadoDecayForcingThreshold = oldDecay;
            Config.simTornadoGenesisDwellSeconds = oldDwell;
            Config.simTornadoGenesisCooldownSeconds = oldCooldown;
            Config.simTornadoMinSrh0to1 = oldSrh;
            Config.simTornadoMinBulkShearMps = oldShear;
            Config.simTornadoMinRotation = oldRotation;
            Config.simTornadoMinRfd = oldRfd;
            Config.simTornadoMinMoisture = oldMoisture;
            Config.simTornadoMaxActivePerSupercell = oldMaxActive;
            Config.simTornadoMaxPerStorm = oldMaxPerStorm;
            Config.simTornadoMaxLifetimeSeconds = oldLifetime;
            Config.simTornadoMaxRadiusMeters = oldRadius;
            Config.simTornadoMaxSpeedBlocksPerSecond = oldSpeed;
        }
    }

    @Test
    public void invalidTornadoConfigFallsBackToDefaults() {
        double oldDwell = Config.simTornadoGenesisDwellSeconds;
        int oldMaxPerStorm = Config.simTornadoMaxPerStorm;
        double oldRotation = Config.simTornadoMinRotation;
        double oldRadius = Config.simTornadoMaxRadiusMeters;
        try {
            Config.simTornadoGenesisDwellSeconds = -1.0D;
            assertTornadoDefaults(Config.simulationConfig());

            Config.simTornadoGenesisDwellSeconds = oldDwell;
            Config.simTornadoMaxPerStorm = 99;
            assertTornadoDefaults(Config.simulationConfig());

            Config.simTornadoMaxPerStorm = oldMaxPerStorm;
            Config.simTornadoMinRotation = 2.0D;
            assertTornadoDefaults(Config.simulationConfig());

            Config.simTornadoMinRotation = oldRotation;
            Config.simTornadoMaxRadiusMeters = 10.0D;
            assertTornadoDefaults(Config.simulationConfig());
        } finally {
            Config.simTornadoGenesisDwellSeconds = oldDwell;
            Config.simTornadoMaxPerStorm = oldMaxPerStorm;
            Config.simTornadoMinRotation = oldRotation;
            Config.simTornadoMaxRadiusMeters = oldRadius;
        }
    }

    @Test
    public void invertedTornadoForcingThresholdsAreRejectedByBuilderAndFallBackToDefaults() {
        assertRejected(
            "decay above maintain",
            SimulationConfig.builder()
                .tornadoDecayForcingThreshold(0.50D)
                .tornadoMaintainForcingThreshold(0.42D));
        assertRejected(
            "maintain above genesis",
            SimulationConfig.builder()
                .tornadoGenesisForcingThreshold(0.40D)
                .tornadoMaintainForcingThreshold(0.42D));
        assertRejected(
            "decay above genesis",
            SimulationConfig.builder()
                .tornadoDecayForcingThreshold(0.90D)
                .tornadoGenesisForcingThreshold(0.58D));
        // Equal thresholds are a valid (degenerate) ordering.
        SimulationConfig equal = SimulationConfig.builder()
            .tornadoGenesisForcingThreshold(0.42D)
            .tornadoMaintainForcingThreshold(0.42D)
            .tornadoDecayForcingThreshold(0.42D)
            .build();
        assertEquals(0.42D, equal.tornadoGenesisForcingThreshold(), 0.0D);
        assertEquals(0.42D, equal.tornadoMaintainForcingThreshold(), 0.0D);
        assertEquals(0.42D, equal.tornadoDecayForcingThreshold(), 0.0D);

        double oldGenesis = Config.simTornadoGenesisForcingThreshold;
        double oldMaintain = Config.simTornadoMaintainForcingThreshold;
        double oldDecay = Config.simTornadoDecayForcingThreshold;
        try {
            Config.simTornadoDecayForcingThreshold = 0.50D;
            assertTornadoDefaults(Config.simulationConfig());

            Config.simTornadoDecayForcingThreshold = oldDecay;
            Config.simTornadoGenesisForcingThreshold = 0.40D;
            assertTornadoDefaults(Config.simulationConfig());
        } finally {
            Config.simTornadoGenesisForcingThreshold = oldGenesis;
            Config.simTornadoMaintainForcingThreshold = oldMaintain;
            Config.simTornadoDecayForcingThreshold = oldDecay;
        }
    }

    @Test
    public void tornadoBuilderValidatesDocumentedRanges() {
        SimulationConfig edges = SimulationConfig.builder()
            .tornadoesEnabled(false)
            .tornadoGenesisForcingThreshold(0.0D)
            .tornadoMaintainForcingThreshold(0.0D)
            .tornadoDecayForcingThreshold(0.0D)
            .tornadoGenesisDwellSeconds(600.0D)
            .tornadoGenesisCooldownSeconds(3600.0D)
            .tornadoMinSrh0to1(500.0D)
            .tornadoMinBulkShearMps(60.0D)
            .tornadoMinRotation(1.0D)
            .tornadoMinRfd(1.0D)
            .tornadoMinMoisture(1.0D)
            .tornadoMaxActivePerSupercell(4)
            .tornadoMaxPerStorm(8)
            .tornadoMaxLifetimeSeconds(3600.0D)
            .tornadoMaxRadiusMeters(600.0D)
            .tornadoMaxSpeedBlocksPerSecond(32.0D)
            .build();
        assertFalse(edges.tornadoesEnabled());
        assertEquals(0.0D, edges.tornadoGenesisForcingThreshold(), 0.0D);
        assertEquals(0.0D, edges.tornadoMaintainForcingThreshold(), 0.0D);
        assertEquals(0.0D, edges.tornadoDecayForcingThreshold(), 0.0D);
        assertEquals(600.0D, edges.tornadoGenesisDwellSeconds(), 0.0D);
        assertEquals(3600.0D, edges.tornadoGenesisCooldownSeconds(), 0.0D);
        assertEquals(500.0D, edges.tornadoMinSrh0to1(), 0.0D);
        assertEquals(60.0D, edges.tornadoMinBulkShearMps(), 0.0D);
        assertEquals(1.0D, edges.tornadoMinRotation(), 0.0D);
        assertEquals(1.0D, edges.tornadoMinRfd(), 0.0D);
        assertEquals(1.0D, edges.tornadoMinMoisture(), 0.0D);
        assertEquals(4, edges.tornadoMaxActivePerSupercell());
        assertEquals(8, edges.tornadoMaxPerStorm());
        assertEquals(3600.0D, edges.tornadoMaxLifetimeSeconds(), 0.0D);
        assertEquals(600.0D, edges.tornadoMaxRadiusMeters(), 0.0D);
        assertEquals(32.0D, edges.tornadoMaxSpeedBlocksPerSecond(), 0.0D);

        assertRejected(
            "tornadoGenesisForcingThreshold above maximum",
            SimulationConfig.builder()
                .tornadoGenesisForcingThreshold(1.1D));
        assertRejected(
            "tornadoMaintainForcingThreshold below minimum",
            SimulationConfig.builder()
                .tornadoMaintainForcingThreshold(-0.1D));
        assertRejected(
            "tornadoDecayForcingThreshold above maximum",
            SimulationConfig.builder()
                .tornadoDecayForcingThreshold(1.1D));
        assertRejected(
            "tornadoGenesisDwellSeconds below minimum",
            SimulationConfig.builder()
                .tornadoGenesisDwellSeconds(-0.1D));
        assertRejected(
            "tornadoGenesisDwellSeconds above maximum",
            SimulationConfig.builder()
                .tornadoGenesisDwellSeconds(600.1D));
        assertRejected(
            "tornadoGenesisCooldownSeconds above maximum",
            SimulationConfig.builder()
                .tornadoGenesisCooldownSeconds(3600.1D));
        assertRejected(
            "tornadoMinSrh0to1 above maximum",
            SimulationConfig.builder()
                .tornadoMinSrh0to1(500.1D));
        assertRejected(
            "tornadoMinBulkShearMps above maximum",
            SimulationConfig.builder()
                .tornadoMinBulkShearMps(60.1D));
        assertRejected(
            "tornadoMinRotation below minimum",
            SimulationConfig.builder()
                .tornadoMinRotation(-0.1D));
        assertRejected(
            "tornadoMinRfd above maximum",
            SimulationConfig.builder()
                .tornadoMinRfd(1.1D));
        assertRejected(
            "tornadoMinMoisture above maximum",
            SimulationConfig.builder()
                .tornadoMinMoisture(1.1D));
        assertRejected(
            "tornadoMaxActivePerSupercell above maximum",
            SimulationConfig.builder()
                .tornadoMaxActivePerSupercell(5));
        assertRejected(
            "tornadoMaxPerStorm above maximum",
            SimulationConfig.builder()
                .tornadoMaxPerStorm(9));
        assertRejected(
            "tornadoMaxLifetimeSeconds above maximum",
            SimulationConfig.builder()
                .tornadoMaxLifetimeSeconds(3600.1D));
        assertRejected(
            "tornadoMaxRadiusMeters below minimum",
            SimulationConfig.builder()
                .tornadoMaxRadiusMeters(19.9D));
        assertRejected(
            "tornadoMaxSpeedBlocksPerSecond below minimum",
            SimulationConfig.builder()
                .tornadoMaxSpeedBlocksPerSecond(0.4D));
    }

    private static void assertTornadoDefaults(SimulationConfig config) {
        assertTrue(config.tornadoesEnabled());
        assertEquals(0.58D, config.tornadoGenesisForcingThreshold(), 0.0D);
        assertEquals(0.42D, config.tornadoMaintainForcingThreshold(), 0.0D);
        assertEquals(0.24D, config.tornadoDecayForcingThreshold(), 0.0D);
        assertEquals(60.0D, config.tornadoGenesisDwellSeconds(), 0.0D);
        assertEquals(180.0D, config.tornadoGenesisCooldownSeconds(), 0.0D);
        assertEquals(75.0D, config.tornadoMinSrh0to1(), 0.0D);
        assertEquals(15.0D, config.tornadoMinBulkShearMps(), 0.0D);
        assertEquals(0.55D, config.tornadoMinRotation(), 0.0D);
        assertEquals(0.20D, config.tornadoMinRfd(), 0.0D);
        assertEquals(0.35D, config.tornadoMinMoisture(), 0.0D);
        assertEquals(1, config.tornadoMaxActivePerSupercell());
        assertEquals(3, config.tornadoMaxPerStorm());
        assertEquals(1200.0D, config.tornadoMaxLifetimeSeconds(), 0.0D);
        assertEquals(120.0D, config.tornadoMaxRadiusMeters(), 0.0D);
        assertEquals(6.0D, config.tornadoMaxSpeedBlocksPerSecond(), 0.0D);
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
