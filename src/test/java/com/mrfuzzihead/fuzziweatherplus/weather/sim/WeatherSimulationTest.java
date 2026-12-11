package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WeatherSimulationTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.75D);

    @Test
    public void autoSpawnCreatesMultipleStormsAndRespectsTheCap() {
        WeatherSimulation simulation = new WeatherSimulation(
            11L,
            SimulationConfig.builder()
                .maxStorms(4)
                .spawnIntervalSeconds(120.0D)
                .spawnRadiusBlocks(4096.0D)
                .build(),
            ENV);

        simulation.tickSeconds(600.0D);

        assertTrue(
            simulation.field()
                .size() > 1);
        assertTrue(
            simulation.field()
                .size() <= 4);
    }

    @Test
    public void sameSeedProducesTheSameStormSequence() {
        WeatherSimulation first = new WeatherSimulation(
            123L,
            SimulationConfig.builder()
                .maxStorms(5)
                .spawnIntervalSeconds(90.0D)
                .spawnRadiusBlocks(4096.0D)
                .build(),
            ENV);
        WeatherSimulation second = new WeatherSimulation(
            123L,
            SimulationConfig.builder()
                .maxStorms(5)
                .spawnIntervalSeconds(90.0D)
                .spawnRadiusBlocks(4096.0D)
                .build(),
            ENV);

        first.tickSeconds(900.0D);
        second.tickSeconds(900.0D);

        assertEquals(
            first.field()
                .size(),
            second.field()
                .size());
        assertEquals(first.status(), second.status());
        assertEquals(
            first.events()
                .size(),
            second.events()
                .size());
        for (int i = 0; i < first.field()
            .size(); i++) {
            Storm a = first.field()
                .storms()
                .get(i);
            Storm b = second.field()
                .storms()
                .get(i);
            assertEquals(a.id(), b.id());
            assertEquals(a.x(), b.x(), 0.0D);
            assertEquals(a.z(), b.z(), 0.0D);
            assertEquals(a.radiusMeters(), b.radiusMeters(), 0.0D);
            assertEquals(a.intensity(), b.intensity(), 0.0D);
        }
    }

    @Test
    public void gameTicksUseTheConfiguredTimeScale() {
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .secondsPerTick(2.0D)
                .build(),
            ENV);

        simulation.tick(10);

        assertEquals(20.0D, simulation.timeSeconds(), 1.0E-9D);
    }

    @Test
    public void fixedStepIsIndependentOfAdapterBatching() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .build();
        WeatherSimulation oneBatch = new WeatherSimulation(17L, config, ENV);
        WeatherSimulation manyBatches = new WeatherSimulation(17L, config, ENV);
        Storm oneStorm = oneBatch.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm manyStorm = manyBatches.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        oneBatch.tickSeconds(60.0D);
        for (int i = 0; i < 60; i++) manyBatches.tickSeconds(1.0D);

        assertEquals(60.0D, oneBatch.timeSeconds(), 1.0E-6D);
        assertEquals(manyBatches.timeSeconds(), oneBatch.timeSeconds(), 1.0E-6D);
        assertEquals(oneStorm.x(), manyStorm.x(), 1.0E-6D);
        assertEquals(oneStorm.z(), manyStorm.z(), 1.0E-6D);
        assertEquals(oneStorm.radiusMeters(), manyStorm.radiusMeters(), 1.0E-6D);
        assertEquals(oneStorm.intensity(), manyStorm.intensity(), 1.0E-6D);
    }

    @Test
    public void tickConvertsGameTicksToSimulatedSeconds() {
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            ENV);

        simulation.tick(20);

        assertEquals(1.0D, simulation.timeSeconds(), 1.0E-9D);
    }

    @Test
    public void clearResetsTheSimulation() {
        WeatherSimulation simulation = new WeatherSimulation(5L, SimulationConfig.defaults(), ENV);
        simulation.tickSeconds(30.0D);
        long eventsBefore = simulation.events()
            .size();
        assertTrue(eventsBefore > 0L);

        simulation.clear();

        assertEquals(0.0D, simulation.timeSeconds(), 0.0D);
        assertEquals(
            0L,
            simulation.events()
                .size());
        assertEquals(
            0,
            simulation.field()
                .size());
        assertEquals(1L, simulation.nextStormId());
    }

    @Test
    public void noStormValuesAreNaNOrInfinite() {
        WeatherSimulation simulation = new WeatherSimulation(
            77L,
            SimulationConfig.builder()
                .maxStorms(6)
                .build(),
            ENV);

        for (int i = 0; i < 2000; i++) {
            simulation.tickSeconds(1.0D);
            for (Storm storm : simulation.field()
                .storms()) {
                assertTrue(Double.isFinite(storm.x()));
                assertTrue(Double.isFinite(storm.z()));
                assertTrue(Double.isFinite(storm.radiusMeters()));
                assertTrue(Double.isFinite(storm.intensity()));
                assertTrue(Double.isFinite(storm.moisture()));
                assertTrue(
                    Double.isFinite(
                        simulation.field()
                            .sample(storm.x(), storm.z()).intensity));
            }
        }
    }

    @Test
    public void fieldSamplingSupportsManyStorms() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(16)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(5L, config, ENV);
        for (int i = 0; i < 16; i++) {
            simulation.spawnStorm(StormMode.SINGLE_CELL, i * 1000.0D, 0.0D);
        }
        simulation.tickSeconds(500.0D);

        long start = System.nanoTime();
        double sink = 0.0D;
        for (int i = 0; i < 100_000; i++) {
            sink += simulation.field()
                .sample((i % 16) * 180.0D, 0.0D).intensity;
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertTrue(sink > 0.0D);
        assertTrue(
            "100k field samples with " + simulation.field()
                .size() + " storms took " + elapsedMs + "ms",
            elapsedMs < 2000L);
    }
}
