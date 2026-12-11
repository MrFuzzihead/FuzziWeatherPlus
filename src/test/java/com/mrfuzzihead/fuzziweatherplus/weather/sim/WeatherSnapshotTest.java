package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WeatherSnapshotTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 2.0D, 0.8D);

    @Test
    public void snapshotRestoresDeterministicFuture() {
        SimulationConfig config = SimulationConfig.builder()
            .maxStorms(4)
            .spawnIntervalSeconds(120.0D)
            .build();
        WeatherSimulation original = new WeatherSimulation(321L, config, ENV);
        original.tickSeconds(700.0D);
        WeatherSnapshot snapshot = original.snapshot();
        assertTrue(snapshot.storms.size() > 0);

        WeatherSimulation restored = new WeatherSimulation(321L, config, ENV);
        restored.restore(snapshot);

        original.tickSeconds(300.0D);
        restored.tickSeconds(300.0D);

        assertEquals(original.timeSeconds(), restored.timeSeconds(), 1.0E-9D);
        assertEquals(original.nextStormId(), restored.nextStormId());
        assertEquals(
            original.field()
                .size(),
            restored.field()
                .size());
        for (int i = 0; i < original.field()
            .size(); i++) {
            Storm a = original.field()
                .storms()
                .get(i);
            Storm b = restored.field()
                .storms()
                .get(i);
            assertEquals(a.id(), b.id());
            assertEquals(a.x(), b.x(), 1.0E-9D);
            assertEquals(a.z(), b.z(), 1.0E-9D);
            assertEquals(a.ageSeconds(), b.ageSeconds(), 1.0E-9D);
            assertEquals(a.radiusMeters(), b.radiusMeters(), 1.0E-9D);
            assertEquals(a.intensity(), b.intensity(), 1.0E-9D);
            assertEquals(a.moisture(), b.moisture(), 1.0E-9D);
            assertEquals(a.stage(), b.stage());
        }
    }

    @Test
    public void snapshotPreservesOffscreenState() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .simulationRadiusBlocks(100.0D)
            .despawnRadiusBlocks(1000.0D)
            .offscreenDespawnSeconds(600.0D)
            .build();
        WeatherSimulation original = new WeatherSimulation(9L, config, ENV);
        Storm storm = original.spawnStorm(StormMode.SINGLE_CELL, 5000.0D, 0.0D);
        original.tickSeconds(30.0D, java.util.Arrays.asList(new WeatherObserver(0.0D, 0.0D)));
        assertEquals(30.0D, storm.offscreenSeconds(), 1.0E-9D);

        WeatherSnapshot snapshot = original.snapshot();
        WeatherSimulation restored = new WeatherSimulation(9L, config, ENV);
        restored.restore(snapshot);
        Storm restoredStorm = restored.field()
            .storms()
            .get(0);

        assertEquals(30.0D, restoredStorm.offscreenSeconds(), 1.0E-9D);
        assertEquals(storm.x(), restoredStorm.x(), 1.0E-9D);
        assertEquals(storm.ageSeconds(), restoredStorm.ageSeconds(), 1.0E-9D);
    }
}
