package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormLifecycleTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);

    @Test
    public void ordinaryCellUsesA20To30MinuteRealWorldLifetime() {
        WeatherSimulation simulation = simulation(ENV, false);
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        assertTrue(storm.lifetimeSeconds() >= 20.0D * 60.0D);
        assertTrue(storm.lifetimeSeconds() <= 30.0D * 60.0D);
    }

    @Test
    public void radiusNeverExceedsTheConfiguredProfileMaximum() {
        WeatherSimulation simulation = simulation(ENV, false);
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        double max = storm.profile()
            .maxRadiusMeters();

        while (storm.active()) {
            simulation.tickSeconds(1.0D);
            assertTrue(storm.radiusMeters() <= max + 1.0E-9D);
        }
    }

    @Test
    public void stormExpiresAtItsLifetime() {
        WeatherSimulation simulation = simulation(ENV, false);
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        double lifetime = storm.lifetimeSeconds();

        simulation.tickSeconds(lifetime - 1.0D);
        assertTrue(storm.active());
        simulation.tickSeconds(2.0D);
        assertFalse(storm.active());
    }

    @Test
    public void stormPassesThroughFormingMatureAndDissipatingStages() {
        WeatherSimulation simulation = simulation(ENV, false);
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        boolean sawForming = false;
        boolean sawMature = false;
        boolean sawDissipating = false;
        double maxRadius = 0.0D;
        double minMatureRadius = Double.MAX_VALUE;

        while (storm.active() && simulation.timeSeconds() < storm.lifetimeSeconds() + 1.0D) {
            simulation.tickSeconds(1.0D);
            sawForming |= storm.stage() == LifecycleStage.FORMING;
            sawMature |= storm.stage() == LifecycleStage.MATURE;
            sawDissipating |= storm.stage() == LifecycleStage.DISSIPATING;
            maxRadius = Math.max(maxRadius, storm.radiusMeters());
            if (storm.stage() == LifecycleStage.MATURE) {
                minMatureRadius = Math.min(minMatureRadius, storm.radiusMeters());
            }
        }

        assertTrue(sawForming);
        assertTrue(sawMature);
        assertTrue(sawDissipating);
        assertTrue(maxRadius > minMatureRadius);
        assertFalse(storm.active());
        assertEquals(
            0,
            simulation.field()
                .size());
    }

    @Test
    public void matureStormRadiusPulses() {
        WeatherSimulation simulation = simulation(ENV, false);
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        double min = Double.MAX_VALUE;
        double max = 0.0D;

        while (simulation.timeSeconds() < storm.lifetimeSeconds() * 0.75D) {
            simulation.tickSeconds(1.0D);
            if (storm.stage() == LifecycleStage.MATURE) {
                min = Math.min(min, storm.radiusMeters());
                max = Math.max(max, storm.radiusMeters());
            }
        }

        assertTrue(max - min > 1.0D);
    }

    @Test
    public void dryEnvironmentProducesLessMoistureAndSmallerStorm() {
        SimulationConfig consumption = SimulationConfig.builder()
            .autoSpawn(false)
            .moistureConsumptionFactor(3.0D)
            .build();
        WeatherSimulation wet = new WeatherSimulation(
            42L,
            consumption,
            new ConstantStormEnvironment(8.0D, 0.0D, 0.95D));
        WeatherSimulation dry = new WeatherSimulation(42L, consumption, new ConstantStormEnvironment(8.0D, 0.0D, 0.0D));
        Storm wetStorm = wet.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm dryStorm = dry.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        for (int i = 0; i < 700; i++) {
            wet.tickSeconds(1.0D);
            dry.tickSeconds(1.0D);
        }

        assertTrue(wetStorm.moisture() > dryStorm.moisture());
        assertTrue(wetStorm.radiusMeters() > dryStorm.radiusMeters());
        assertTrue(!dryStorm.active());
        assertTrue(wetStorm.active());
    }

    @Test
    public void sameSeedAndCallsProduceIdenticalLifecycle() {
        WeatherSimulation first = simulation(ENV, false, 1234L);
        WeatherSimulation second = simulation(ENV, false, 1234L);
        Storm firstStorm = first.spawnStorm(StormMode.SINGLE_CELL, 10.0D, -20.0D);
        Storm secondStorm = second.spawnStorm(StormMode.SINGLE_CELL, 10.0D, -20.0D);

        for (int i = 0; i < 800; i++) {
            first.tickSeconds(1.0D);
            second.tickSeconds(1.0D);
        }

        assertEquals(firstStorm.x(), secondStorm.x(), 0.0D);
        assertEquals(firstStorm.z(), secondStorm.z(), 0.0D);
        assertEquals(firstStorm.radiusMeters(), secondStorm.radiusMeters(), 0.0D);
        assertEquals(firstStorm.intensity(), secondStorm.intensity(), 0.0D);
        assertEquals(firstStorm.moisture(), secondStorm.moisture(), 0.0D);
        assertEquals(firstStorm.stage(), secondStorm.stage());
    }

    private static WeatherSimulation simulation(StormEnvironment environment, boolean autoSpawn) {
        return simulation(environment, autoSpawn, 42L);
    }

    private static WeatherSimulation simulation(StormEnvironment environment, boolean autoSpawn, long seed) {
        return new WeatherSimulation(
            seed,
            SimulationConfig.builder()
                .autoSpawn(autoSpawn)
                .build(),
            environment);
    }
}
