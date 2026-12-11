package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class WeatherInterestTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);

    @Test
    public void offscreenStormPausesAndResumesWhenObserverReturns() {
        WeatherSimulation simulation = simulation();
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        long id = storm.id();

        simulation.tickSeconds(10.0D, observers(0.0D));
        double ageAfterNear = storm.ageSeconds();
        double xAfterNear = storm.x();
        assertTrue(ageAfterNear > 0.0D);

        simulation.tickSeconds(10.0D, observers(5000.0D));
        assertEquals(ageAfterNear, storm.ageSeconds(), 1.0E-9D);
        assertEquals(xAfterNear, storm.x(), 1.0E-9D);

        simulation.tickSeconds(10.0D, observers(0.0D));
        assertTrue(storm.ageSeconds() > ageAfterNear);
        assertEquals(id, storm.id());
    }

    @Test
    public void farStormDespawnsAfterTheOffscreenBudget() {
        WeatherSimulation simulation = simulation();
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 5000.0D, 0.0D);

        simulation.tickSeconds(61.0D, observers(0.0D));

        assertFalse(storm.active());
        assertEquals(
            0,
            simulation.field()
                .size());
    }

    @Test
    public void emptyObserverListPausesAndDoesNotSpawn() {
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .maxStorms(4)
                .spawnIntervalSeconds(60.0D)
                .simulationRadiusBlocks(500.0D)
                .despawnRadiusBlocks(1000.0D)
                .offscreenDespawnSeconds(60.0D)
                .build(),
            ENV);

        simulation.tickSeconds(120.0D, Collections.<WeatherObserver>emptyList());

        assertEquals(
            0,
            simulation.field()
                .size());
    }

    private static WeatherSimulation simulation() {
        return new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .simulationRadiusBlocks(500.0D)
                .despawnRadiusBlocks(1000.0D)
                .offscreenDespawnSeconds(60.0D)
                .build(),
            ENV);
    }

    private static List<WeatherObserver> observers(double x) {
        return Arrays.asList(new WeatherObserver(x, 0.0D));
    }
}
