package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormClimateInfluenceTest {

    @Test
    public void unstableClimateBiasesStormsStrongerAndLonger() {
        Storm stable = spawnWithInstability(0.1D);
        Storm unstable = spawnWithInstability(0.9D);

        assertTrue(unstable.peakIntensity() >= stable.peakIntensity());
        assertTrue(unstable.lifetimeSeconds() >= stable.lifetimeSeconds());
        assertTrue(unstable.targetRadiusMeters() >= stable.targetRadiusMeters());
        unstable.tick(100.0D, new ConstantStormEnvironment(8.0D, 0.0D, 0.8D, 0.5D, 0.9D), simulationConfig());
        stable.tick(100.0D, new ConstantStormEnvironment(8.0D, 0.0D, 0.8D, 0.5D, 0.1D), simulationConfig());
        assertTrue(unstable.intensity() >= stable.intensity());
        assertTrue(
            unstable.lifetimeSeconds() <= unstable.profile()
                .maxLifetimeSeconds());
        assertTrue(
            unstable.peakIntensity() <= unstable.profile()
                .maxPeakIntensity());
    }

    private static SimulationConfig simulationConfig() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .build();
    }

    private static Storm spawnWithInstability(double instability) {
        WeatherSimulation simulation = new WeatherSimulation(
            77L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D, 0.5D, instability));
        return simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
    }
}
