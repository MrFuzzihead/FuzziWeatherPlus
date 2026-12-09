package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

/** Headless proof that two observers can see two different local weather states. */
public class MultiplayerTruthTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);

    @Test
    public void twoObserversCanBeWetAndDryIndependently() {
        WeatherSimulation simulation = new WeatherSimulation(
            77L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .simulationRadiusBlocks(1000.0D)
                .build(),
            ENV);
        Storm first = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm second = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 2000.0D, 0.0D);
        WeatherObserver atFirst = new WeatherObserver(first.x(), first.z());
        WeatherObserver atSecond = new WeatherObserver(second.x(), second.z());
        WeatherObserver dry = new WeatherObserver(1000.0D, 0.0D);

        simulation.tickSeconds(5.0D, Arrays.asList(atFirst, atSecond, dry));

        TruthSnapshot firstTruth = WeatherTruthProjection
            .project(simulation.field(), Arrays.asList(atFirst), TruthMode.ANY_ACTIVE_NEAR_OBSERVER);
        TruthSnapshot secondTruth = WeatherTruthProjection
            .project(simulation.field(), Arrays.asList(atSecond), TruthMode.ANY_ACTIVE_NEAR_OBSERVER);
        TruthSnapshot dryTruth = WeatherTruthProjection
            .project(simulation.field(), Arrays.asList(dry), TruthMode.ANY_ACTIVE_NEAR_OBSERVER);

        assertTrue(firstTruth.raining);
        assertTrue(secondTruth.raining);
        assertFalse(dryTruth.raining);
    }

    @Test
    public void offscreenStormPausesButTheOtherObserverKeepsTheirsActive() {
        WeatherSimulation simulation = new WeatherSimulation(
            78L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .simulationRadiusBlocks(500.0D)
                .despawnRadiusBlocks(1000.0D)
                .offscreenDespawnSeconds(60.0D)
                .build(),
            ENV);
        Storm near = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm far = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 5000.0D, 0.0D);
        WeatherObserver nearObserver = new WeatherObserver(near.x(), near.z());

        double farAge = far.ageSeconds();
        simulation.tickSeconds(30.0D, Arrays.asList(nearObserver));

        assertTrue(near.active());
        assertTrue(far.active());
        assertTrue(far.ageSeconds() == farAge);
        assertTrue(far.offscreenSeconds() > 0.0D);
    }
}
