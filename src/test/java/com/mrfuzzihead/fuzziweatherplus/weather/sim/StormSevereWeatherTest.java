package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormSevereWeatherTest {

    @Test
    public void squallLineElongatesAcrossTheWindAndProducesHail() {
        WeatherSimulation simulation = new WeatherSimulation(
            7L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(10.0D, 2.0D, 0.9D, 0.8D, 0.8D));
        Storm storm = simulation.spawnMatureStorm(StormMode.SQUALL_LINE, 0.0D, 0.0D);
        simulation.tickSeconds(1.0D);

        assertTrue(storm.elongation() > 1.0D);
        assertTrue(Math.abs(storm.orientationRadians() - (Math.atan2(2.0D, 10.0D) + Math.PI * 0.5D)) < 1.0E-9D);
        assertTrue(storm.hailIntensity() > 0.0D);
        assertTrue(
            simulation.field()
                .intensityAt(0.0D, storm.radiusMeters() * 1.5D) > 0.0D);
        assertFalse(
            simulation.field()
                .intensityAt(storm.radiusMeters() * 1.5D, 0.0D) > 0.0D);
    }

    @Test
    public void matureStormProducesDeterministicLightningStrikes() {
        WeatherSimulation first = lightningSimulation();
        WeatherSimulation second = lightningSimulation();
        first.tickSeconds(180.0D);
        second.tickSeconds(180.0D);

        assertTrue(first.lightningCount() > 0L);
        assertTrue(first.lightningCount() == second.lightningCount());
    }

    private static WeatherSimulation lightningSimulation() {
        WeatherSimulation simulation = new WeatherSimulation(
            11L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(5.0D, 0.0D, 0.9D, 0.8D, 0.9D));
        simulation.spawnMatureStorm(StormMode.SQUALL_LINE, 0.0D, 0.0D);
        return simulation;
    }
}
