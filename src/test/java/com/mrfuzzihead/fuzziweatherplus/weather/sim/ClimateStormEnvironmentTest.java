package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;

public class ClimateStormEnvironmentTest {

    @Test
    public void climateTemperatureAndHumidityFeedStormEnvironment() {
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D);
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.2D, 0.5D, 64.0D),
            config,
            new SeasonClock(7.0D));
        ClimateStormEnvironment environment = new ClimateStormEnvironment(
            provider,
            new SinusoidalWindSource(),
            () -> 0L);

        assertEquals(0.2D, environment.temperatureAt(0.0D, 0.0D, 0.0D), 1.0E-9D);
        assertEquals(0.55D, environment.moistureSupplyAt(0.0D, 0.0D, 0.0D), 1.0E-9D);
    }

    @Test
    public void climateProviderExposesInstabilityToStorms() {
        ClimateStormEnvironment environment = new ClimateStormEnvironment(
            new ClimateProvider(
                new ConstantClimateSource(0.5D, 0.9D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D),
                new SeasonClock(7.0D)),
            new SinusoidalWindSource(),
            () -> 0L);

        assertTrue(environment.instabilityAt(0.0D, 0.0D, 0.0D) > 0.0D);
    }

    @Test
    public void coldClimateSpawnsSnowThroughTheAdapter() {
        ClimateStormEnvironment environment = new ClimateStormEnvironment(
            new ClimateProvider(
                new ConstantClimateSource(0.1D, 0.8D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D),
                new SeasonClock(7.0D)),
            new SinusoidalWindSource(),
            () -> 0L);
        WeatherSimulation simulation = new WeatherSimulation(
            1L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            environment);

        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        assertEquals(PrecipitationType.SNOW, storm.precipitationType());
    }
}
