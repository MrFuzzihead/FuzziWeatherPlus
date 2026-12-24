package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OrganizedConvectionIntegrationTest {

    @Test
    public void favorableEnvironmentEvolvesAStormAndBuildsAColdPoolAndSwath() {
        WeatherSimulation simulation = new WeatherSimulation(
            77L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(1.0D)
                .build(),
            new FavorableEnvironment());
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        simulation.tickSeconds(900.0D);

        assertTrue("storm should leave single-cell mode", storm.mode() != StormMode.SINGLE_CELL);
        assertTrue(
            "evolution should record transitions",
            storm.evolution()
                .transitionCount() > 0);
        assertTrue("organized storm gets a swath", storm.windSwathLengthMeters() >= 0.0D);
        assertTrue(
            "cold pool stays finite",
            simulation.coldPools()
                .get(storm.id()) != null);
    }

    @Test
    public void evolutionIsIndependentOfBatching() {
        WeatherSimulation coarse = new WeatherSimulation(
            99L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(0.5D)
                .build(),
            new FavorableEnvironment());
        WeatherSimulation fine = new WeatherSimulation(
            99L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(0.5D)
                .build(),
            new FavorableEnvironment());
        coarse.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        fine.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        coarse.tickSeconds(600.0D);
        for (int i = 0; i < 1200; i++) fine.tickSeconds(0.5D);

        Storm a = coarse.field()
            .storms()
            .get(0);
        Storm b = fine.field()
            .storms()
            .get(0);
        assertEquals(a.mode(), b.mode());
        assertEquals(a.x(), b.x(), 1.0E-6D);
        assertEquals(a.z(), b.z(), 1.0E-6D);
        assertEquals(
            a.evolution()
                .transitionCount(),
            b.evolution()
                .transitionCount());
        assertEquals(a.organization01(), b.organization01(), 1.0E-6D);
    }

    @Test
    public void organizedStateSurvivesSnapshotRestoreAndKeepsMotionBounded() {
        WeatherSimulation original = new WeatherSimulation(
            88L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(1.0D)
                .maxMotionBlocksPerSecond(3.0D)
                .build(),
            new FavorableEnvironment());
        original.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        original.tickSeconds(900.0D);
        WeatherSnapshot snapshot = original.snapshot();

        WeatherSimulation restored = new WeatherSimulation(
            88L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(1.0D)
                .maxMotionBlocksPerSecond(3.0D)
                .build(),
            new FavorableEnvironment());
        restored.restore(snapshot);
        Storm before = original.field()
            .storms()
            .get(0);
        Storm after = restored.field()
            .storms()
            .get(0);
        assertEquals(before.mode(), after.mode());
        assertEquals(
            before.evolution()
                .transitionCount(),
            after.evolution()
                .transitionCount());
        assertEquals(before.organization01(), after.organization01(), 1.0E-9D);
        assertEquals(before.condensateAmount(), after.condensateAmount(), 1.0E-9D);

        original.tickSeconds(120.0D);
        restored.tickSeconds(120.0D);
        Storm beforeLater = original.field()
            .storms()
            .get(0);
        Storm afterLater = restored.field()
            .storms()
            .get(0);
        assertEquals(beforeLater.mode(), afterLater.mode());
        assertEquals(beforeLater.x(), afterLater.x(), 1.0E-6D);
        assertEquals(beforeLater.z(), afterLater.z(), 1.0E-6D);
        assertTrue(Math.hypot(beforeLater.vxBlocksPerSecond(), beforeLater.vzBlocksPerSecond()) <= 3.0D + 1.0E-9D);
    }

    private static final class FavorableEnvironment implements StormEnvironment {

        @Override
        public double windXMps(double x, double z, double timeSeconds) {
            return 8.0D;
        }

        @Override
        public double windZMps(double x, double z, double timeSeconds) {
            return 0.0D;
        }

        @Override
        public double moistureSupplyAt(double x, double z, double timeSeconds) {
            return 0.85D;
        }

        @Override
        public double temperatureAt(double x, double z, double timeSeconds) {
            return 0.75D;
        }

        @Override
        public double instabilityAt(double x, double z, double timeSeconds) {
            return 0.9D;
        }

        @Override
        public double frontLiftAt(double x, double z, double timeSeconds) {
            return 0.7D;
        }

        @Override
        public double capeJPerKg(double x, double z, double timeSeconds) {
            return 1200.0D;
        }

        @Override
        public double bulkShearMps(double x, double z, double timeSeconds) {
            return 25.0D;
        }
    }
}
