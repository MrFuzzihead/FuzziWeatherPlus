package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormMergeTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);

    @Test
    public void contactingStormsMergeIntoOne() {
        WeatherSimulation simulation = simulation();
        Storm first = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm second = simulation.spawnStorm(StormMode.SINGLE_CELL, 1.0D, 0.0D);
        assertTrue(first.active());
        assertTrue(second.active());

        simulation.tickSeconds(1.0D);

        assertEquals(
            1,
            simulation.field()
                .size());
        assertTrue(
            simulation.events()
                .stream()
                .anyMatch(SimulationEvent::isMerge));
        assertTrue(first.active() || second.active());
        assertTrue(!first.active() || !second.active());
    }

    @Test
    public void separatedStormsDoNotMerge() {
        WeatherSimulation simulation = simulation();
        simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.spawnStorm(StormMode.SINGLE_CELL, 3000.0D, 0.0D);

        simulation.tickSeconds(1.0D);

        assertEquals(
            2,
            simulation.field()
                .size());
        assertFalse(
            simulation.events()
                .stream()
                .anyMatch(SimulationEvent::isMerge));
    }

    @Test
    public void mergedStormCombinesRadiusAndIntensity() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .build();
        Storm first = matureStorm(1L, 0.0D, 0.0D, config);
        Storm second = matureStorm(2L, 10.0D, 0.0D, config);
        double beforeRadius = Math.max(first.radiusMeters(), second.radiusMeters());
        double beforeIntensity = Math.max(first.intensity(), second.intensity());

        first.absorb(second, config);

        assertTrue(first.active());
        assertFalse(second.active());
        assertEquals(first.id(), second.mergedIntoId());
        assertTrue(first.radiusMeters() > beforeRadius);
        assertTrue(first.intensity() > beforeIntensity);
        assertTrue(first.moisture() > 0.0D);
    }

    @Test
    public void mergeDoesNotRegressTheLifecyclePhase() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .build();
        Storm older = new Storm(
            1L,
            StormProfile.SINGLE_CELL,
            0.0D,
            0.0D,
            1500.0D,
            0.8D,
            500.0D,
            0.8D,
            0.0D,
            config.coreFraction());
        older.tick(1300.0D, ENV, config);
        Storm younger = new Storm(
            2L,
            StormProfile.SINGLE_CELL,
            10.0D,
            0.0D,
            1500.0D,
            0.8D,
            500.0D,
            0.8D,
            0.0D,
            config.coreFraction());
        double phaseBefore = older.phase();

        older.absorb(younger, config);

        assertTrue(older.phase() >= phaseBefore - 1.0E-9D);
    }

    private static Storm matureStorm(long id, double x, double z, SimulationConfig config) {
        StormProfile profile = StormProfile.SINGLE_CELL;
        Storm storm = new Storm(
            id,
            profile,
            x,
            z,
            profile.minLifetimeSeconds(),
            profile.maxPeakIntensity(),
            profile.maxRadiusMeters() * 0.7D,
            0.85D,
            0.0D,
            config.coreFraction());
        storm.tick(profile.minLifetimeSeconds() * 0.45D, ENV, config);
        return storm;
    }

    private static WeatherSimulation simulation() {
        return new WeatherSimulation(
            99L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            ENV);
    }
}
