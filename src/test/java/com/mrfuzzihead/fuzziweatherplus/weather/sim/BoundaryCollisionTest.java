package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Golden checks for deterministic cell initiation at a collision between two storm outflow boundaries. */
public class BoundaryCollisionTest {

    @Test
    public void collidingOutflowBoundariesInitiateANewCellOnTheBridge() {
        WeatherSimulation simulation = simulation();
        simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 350.0D, 0.0D);

        simulation.tickSeconds(1.0D);

        assertEquals(
            3,
            simulation.field()
                .size());
        long spawned = 0L;
        for (SimulationEvent event : simulation.events()) {
            if (event.type == SimulationEvent.Type.SPAWNED) spawned++;
        }
        assertEquals(3L, spawned);
    }

    @Test
    public void separatedOutflowBoundariesDoNotSpawn() {
        WeatherSimulation simulation = simulation();
        simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 900.0D, 0.0D);

        simulation.tickSeconds(1.0D);

        assertEquals(
            2,
            simulation.field()
                .size());
    }

    @Test
    public void collisionSpawnIsRateLimited() {
        WeatherSimulation simulation = simulation();
        simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 350.0D, 0.0D);

        simulation.tickSeconds(1.0D);
        int afterFirstCollision = simulation.field()
            .size();
        simulation.tickSeconds(1.0D);

        assertEquals(3, afterFirstCollision);
        assertEquals(
            afterFirstCollision,
            simulation.field()
                .size());
    }

    @Test
    public void snapshotPreservesTheCollisionCooldown() {
        WeatherSimulation original = simulation();
        original.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        original.spawnMatureStorm(StormMode.SINGLE_CELL, 350.0D, 0.0D);
        original.tickSeconds(1.0D);
        assertTrue(original.boundaryCollisionCooldownSeconds() > 0.0D);

        WeatherSimulation restored = simulation();
        restored.restore(original.snapshot());

        assertEquals(original.boundaryCollisionCooldownSeconds(), restored.boundaryCollisionCooldownSeconds(), 0.0D);
    }

    private static WeatherSimulation simulation() {
        StormProfile profile = StormProfile.singleCell(600.0D, 600.0D, 0.20D, 0.75D, 200.0D, 200.0D, 0.8D, 0.8D);
        return new WeatherSimulation(
            23L,
            SimulationConfig.builder()
                .autoSpawn(true)
                .initialSpawnDelaySeconds(1.0E9D)
                .singleCellProfile(profile)
                .build(),
            new ConstantStormEnvironment(0.0D, 0.0D, 0.8D));
    }
}
