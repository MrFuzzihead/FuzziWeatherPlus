package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OrganizedFootprintTest {

    @Test
    public void bowAndMcsFootprintsAreElongatedAlongTheLine() {
        for (StormMode mode : new StormMode[] { StormMode.BOW_ECHO, StormMode.MCS }) {
            WeatherSimulation simulation = new WeatherSimulation(
                31L,
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .build(),
                new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
            Storm storm = simulation.spawnMatureStorm(mode, 0.0D, 0.0D);
            simulation.tickSeconds(1.0D);
            double radius = storm.radiusMeters();
            assertTrue(
                mode + " line footprint",
                simulation.field()
                    .intensityAt(0.0D, radius * 1.4D) > 0.0D);
            assertTrue(
                mode + " cross-line footprint stays bounded",
                simulation.field()
                    .intensityAt(radius * 1.4D, 0.0D) <= 1.0E-9D);
        }
    }
}
