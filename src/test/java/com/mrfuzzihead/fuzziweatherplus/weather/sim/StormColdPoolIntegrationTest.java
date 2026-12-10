package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormColdPoolIntegrationTest {

    @Test
    public void spawnedStormHasAMovingColdPoolThatIsRemovedOnClear() {
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        assertNotNull(
            simulation.coldPools()
                .get(storm.id()));
        simulation.tickSeconds(20.0D);
        assertTrue(
            simulation.coldPools()
                .get(storm.id())
                .x() > 0.0D);

        simulation.clear();
        assertEquals(
            0,
            simulation.coldPools()
                .pools()
                .size());
    }

    @Test
    public void restoredStormRebuildsItsColdPool() {
        WeatherSimulation original = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        original.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        WeatherSnapshot snapshot = original.snapshot();

        WeatherSimulation restored = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        restored.restore(snapshot);

        assertEquals(
            1,
            restored.coldPools()
                .pools()
                .size());
    }
}
