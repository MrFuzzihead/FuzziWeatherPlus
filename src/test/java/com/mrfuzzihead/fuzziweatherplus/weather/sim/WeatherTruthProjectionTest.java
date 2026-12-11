package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class WeatherTruthProjectionTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);

    @Test
    public void nearObserverModeSeesRainOnlyUnderTheStorm() {
        WeatherSimulation simulation = simulation();
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.tickSeconds(400.0D);

        TruthSnapshot wet = WeatherTruthProjection.project(
            simulation.field(),
            Arrays.asList(new WeatherObserver(storm.x(), storm.z())),
            TruthMode.ANY_ACTIVE_NEAR_OBSERVER);
        TruthSnapshot dry = WeatherTruthProjection.project(
            simulation.field(),
            Arrays.asList(new WeatherObserver(storm.x() + 5000.0D, storm.z())),
            TruthMode.ANY_ACTIVE_NEAR_OBSERVER);

        assertTrue(wet.raining);
        assertTrue(wet.rainStrength > 0.0D);
        assertFalse(dry.raining);
    }

    @Test
    public void twoObserversProjectTheMaximumLocalRain() {
        WeatherSimulation simulation = simulation();
        Storm first = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm second = simulation.spawnStorm(StormMode.SINGLE_CELL, 1000.0D, 0.0D);
        simulation.tickSeconds(400.0D);

        TruthSnapshot projection = WeatherTruthProjection.project(
            simulation.field(),
            Arrays.asList(new WeatherObserver(first.x(), first.z()), new WeatherObserver(second.x(), second.z())),
            TruthMode.ANY_ACTIVE_NEAR_OBSERVER);

        assertTrue(projection.raining);
        assertTrue(projection.rainStrength >= Math.min(first.intensity(), second.intensity()) - 1.0E-6D);
    }

    @Test
    public void anyActiveSystemModeSeesOffscreenStorms() {
        WeatherSimulation simulation = simulation();
        simulation.spawnStorm(StormMode.SINGLE_CELL, 5000.0D, 0.0D);
        simulation.tickSeconds(400.0D);

        TruthSnapshot projection = WeatherTruthProjection
            .project(simulation.field(), Collections.<WeatherObserver>emptyList(), TruthMode.ANY_ACTIVE_SYSTEM);

        assertTrue(projection.raining);
        assertTrue(projection.rainStrength > 0.0D);
    }

    @Test
    public void noObserversMeansNoNearObserverRain() {
        WeatherSimulation simulation = simulation();
        simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        TruthSnapshot projection = WeatherTruthProjection
            .project(simulation.field(), Collections.<WeatherObserver>emptyList(), TruthMode.ANY_ACTIVE_NEAR_OBSERVER);

        assertFalse(projection.raining);
        assertEquals(0.0D, projection.rainStrength, 0.0D);
    }

    private static WeatherSimulation simulation() {
        return new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            ENV);
    }
}
