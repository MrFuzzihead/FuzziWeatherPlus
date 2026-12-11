package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;

public class StormColdPoolIntegrationTest {

    @Test
    public void spawnedStormHasAMovingColdPoolThatIsRemovedOnClear() {
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        assertNotNull(
            simulation.coldPools()
                .get(storm.id()));
        simulation.tickSeconds(20.0D);
        assertTrue(
            simulation.coldPools()
                .get(storm.id())
                .x() > 0.0D);

        simulation.clear();
        assertEquals(
            0,
            simulation.coldPools()
                .pools()
                .size());
    }

    @Test
    public void runtimeCanShareItsColdPoolFieldWithTheClimateProvider() {
        ColdPoolField shared = new ColdPoolField();
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D),
            shared);
        Storm storm = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        assertSame(shared, simulation.coldPools());
        assertNotNull(shared.get(storm.id()));
    }

    @Test
    public void restoredSimulationRepopulatesASharedColdPoolField() {
        ColdPoolField shared = new ColdPoolField();
        WeatherSimulation original = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D),
            shared);
        original.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        WeatherSnapshot snapshot = original.snapshot();

        shared.clear();
        WeatherSimulation restored = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D),
            shared);
        restored.restore(snapshot);

        assertEquals(
            1,
            shared.pools()
                .size());
        assertEquals(shared, restored.coldPools());
    }

    @Test
    public void spawnedStormOutflowReachesASharedClimateProvider() {
        ColdPoolField shared = new ColdPoolField();
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            null,
            null,
            null,
            null,
            ClimateMode.SIMULATION,
            shared);
        WeatherSimulation simulation = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D),
            shared);
        simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        double center = provider.sample(0.0D, 0.0D, 0L).temperatureCelsius;
        double outside = provider.sample(1000.0D, 0.0D, 0L).temperatureCelsius;

        assertTrue(center < outside - 1.0D);
    }

    @Test
    public void restoredStormRebuildsItsColdPool() {
        WeatherSimulation original = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        original.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        WeatherSnapshot snapshot = original.snapshot();

        WeatherSimulation restored = new WeatherSimulation(
            5L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        restored.restore(snapshot);

        assertEquals(
            1,
            restored.coldPools()
                .pools()
                .size());
    }
}
