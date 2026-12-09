package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SimulationConfigTest {

    @Test
    public void configuredSingleCellProfileIsUsedBySpawnedStorms() {
        StormProfile profile = StormProfile.singleCell(60.0D, 120.0D, 0.20D, 0.70D, 100.0D, 150.0D, 0.5D, 0.6D);
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .singleCellProfile(profile)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(
            1L,
            config,
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));

        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        assertTrue(storm.lifetimeSeconds() >= 60.0D);
        assertTrue(storm.lifetimeSeconds() <= 120.0D);
        assertTrue(storm.targetRadiusMeters() >= 100.0D);
        assertTrue(storm.targetRadiusMeters() <= 150.0D);
        assertTrue(storm.peakIntensity() >= 0.5D);
        assertTrue(storm.peakIntensity() <= 0.6D);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invertedLifetimeProfileIsRejected() {
        SimulationConfig.builder()
            .singleCellProfile(StormProfile.singleCell(120.0D, 60.0D, 0.20D, 0.70D, 100.0D, 150.0D, 0.5D, 0.6D))
            .build();
    }

    @Test
    public void defaultsMatchTheDocumentedSimulationEnvelope() {
        SimulationConfig config = SimulationConfig.defaults();
        assertEquals(0.05D, config.secondsPerTick(), 0.0D);
        assertEquals(8, config.maxStorms());
        assertEquals(300.0D, config.spawnIntervalSeconds(), 0.0D);
        assertEquals(2048.0D, config.spawnRadiusBlocks(), 0.0D);
        assertEquals(2048.0D, config.simulationRadiusBlocks(), 0.0D);
        assertEquals(4096.0D, config.despawnRadiusBlocks(), 0.0D);
        assertEquals(
            400.0D,
            config.singleCellProfile()
                .minRadiusMeters(),
            0.0D);
        assertEquals(
            800.0D,
            config.singleCellProfile()
                .maxRadiusMeters(),
            0.0D);
    }
}
