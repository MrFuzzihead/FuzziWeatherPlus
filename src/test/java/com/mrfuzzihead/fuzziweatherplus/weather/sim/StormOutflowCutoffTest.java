package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;

public class StormOutflowCutoffTest {

    @Test
    public void anotherStormsOutflowRemovesMoistureFromTheInflow() {
        WeatherSimulation baseline = simulation();
        WeatherSimulation overlapped = simulation();
        ColdPoolField shared = overlapped.coldPools();
        shared.add(new ColdPool(99L, 0.0D, 0.0D, 100.0D, -6.0D, 0.1D, 1.0D, 0.0D, 0.0D));

        Storm plain = baseline.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm cutOff = overlapped.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        double plainBefore = plain.moisture();
        double cutOffBefore = cutOff.moisture();

        baseline.tickSeconds(10.0D);
        overlapped.tickSeconds(10.0D);

        assertTrue(cutOff.moisture() < plain.moisture());
        assertTrue(cutOff.moisture() < cutOffBefore);
        assertTrue(plain.moisture() > 0.0D || plainBefore > 0.0D);
        assertTrue(cutOff.lifetimeSeconds() <= cutOff.ageSeconds() + 90.0D);
        assertTrue(plain.lifetimeSeconds() > plain.ageSeconds() + 90.0D);
    }

    @Test
    public void upwindOutflowSuppressesMoreThanDownwindOutflow() {
        WeatherSimulation baseline = simulation();
        WeatherSimulation upwind = simulation();
        WeatherSimulation downwind = simulation();
        upwind.coldPools()
            .add(new ColdPool(99L, -60.0D, 0.0D, 100.0D, -6.0D, 0.1D, 1.0D, 0.0D, 0.0D));
        downwind.coldPools()
            .add(new ColdPool(98L, 60.0D, 0.0D, 100.0D, -6.0D, 0.1D, 1.0D, 0.0D, 0.0D));

        Storm plain = baseline.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm upwindStorm = upwind.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        Storm downwindStorm = downwind.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);

        baseline.tickSeconds(1.0D);
        upwind.tickSeconds(1.0D);
        downwind.tickSeconds(1.0D);

        assertTrue(upwindStorm.moisture() < downwindStorm.moisture());
        assertTrue(Math.abs(downwindStorm.moisture() - plain.moisture()) < 1.0E-9D);
    }

    private static WeatherSimulation simulation() {
        return new WeatherSimulation(
            17L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
    }
}
