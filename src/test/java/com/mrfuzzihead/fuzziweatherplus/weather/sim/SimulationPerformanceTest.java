package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SimulationPerformanceTest {

    @Test
    public void cappedSimulationAndFieldPathStayInsideALooseBudget() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(8)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(
            123L,
            config,
            new ConstantStormEnvironment(8.0D, 2.0D, 0.8D));
        for (int i = 0; i < 8; i++) {
            simulation.spawnStorm(StormMode.SINGLE_CELL, i * 2000.0D, 0.0D);
        }

        long tickStart = System.nanoTime();
        simulation.tickSeconds(1000.0D);
        long tickMillis = (System.nanoTime() - tickStart) / 1_000_000L;

        long sampleStart = System.nanoTime();
        double sink = 0.0D;
        for (int i = 0; i < 200_000; i++) {
            sink += simulation.field()
                .intensityAt(
                    simulation.field()
                        .storms()
                        .get(i % 8)
                        .x(),
                    simulation.field()
                        .storms()
                        .get(i % 8)
                        .z());
        }
        long sampleMillis = (System.nanoTime() - sampleStart) / 1_000_000L;

        assertTrue("1000s with 8 storms took " + tickMillis + "ms", tickMillis < 2000L);
        assertTrue("200k scalar field samples took " + sampleMillis + "ms", sampleMillis < 2000L);
        assertTrue(sink > 0.0D);
    }
}
