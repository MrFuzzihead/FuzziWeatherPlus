package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PrecipitationTypeTest {

    @Test
    public void coldEnvironmentSpawnsSnowAndWarmEnvironmentSpawnsRain() {
        WeatherSimulation cold = simulation(0.10D);
        WeatherSimulation warm = simulation(0.80D);

        assertEquals(
            PrecipitationType.SNOW,
            cold.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D)
                .precipitationType());
        assertEquals(
            PrecipitationType.RAIN,
            warm.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D)
                .precipitationType());
    }

    private static WeatherSimulation simulation(double temperature) {
        return new WeatherSimulation(
            1L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D, temperature));
    }
}
