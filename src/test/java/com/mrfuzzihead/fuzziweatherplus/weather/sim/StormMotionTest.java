package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormMotionTest {

    @Test
    public void stormMovesWithTheEnvironmentWind() {
        WeatherSimulation simulation = new WeatherSimulation(
            7L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(10.0D, 5.0D, 0.8D));
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        double startX = storm.x();
        double startZ = storm.z();

        for (int i = 0; i < 100; i++) simulation.tickSeconds(1.0D);

        assertTrue(storm.x() > startX);
        assertTrue(storm.z() > startZ);
    }

    @Test
    public void motionIsCappedForGameplay() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(
            7L,
            config,
            new ConstantStormEnvironment(1000.0D, 0.0D, 0.8D));
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        for (int i = 0; i < 100; i++) simulation.tickSeconds(1.0D);

        assertTrue(storm.vxBlocksPerSecond() <= config.maxMotionBlocksPerSecond() + 1.0E-9D);
        assertTrue(storm.x() <= config.maxMotionBlocksPerSecond() * 100.0D + 1.0E-6D);
    }

    @Test
    public void zeroWindDoesNotMoveStorm() {
        WeatherSimulation simulation = new WeatherSimulation(
            7L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(0.0D, 0.0D, 0.8D));
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 12.0D, -3.0D);

        for (int i = 0; i < 100; i++) simulation.tickSeconds(1.0D);

        assertEquals(12.0D, storm.x(), 0.0D);
        assertEquals(-3.0D, storm.z(), 0.0D);
    }
}
