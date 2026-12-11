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

    @Test
    public void movingStormReclassifiesWhenItCrossesTheFreezingLine() {
        StormEnvironment shifting = new StormEnvironment() {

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
                return 0.8D;
            }

            @Override
            public double temperatureAt(double x, double z, double timeSeconds) {
                return x < 0.0D ? 0.1D : 0.8D;
            }
        };
        WeatherSimulation simulation = new WeatherSimulation(
            2L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            shifting);
        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, -200.0D, 0.0D);
        assertEquals(PrecipitationType.SNOW, storm.precipitationType());

        simulation.tickSeconds(300.0D);

        assertEquals(PrecipitationType.RAIN, storm.precipitationType());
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
