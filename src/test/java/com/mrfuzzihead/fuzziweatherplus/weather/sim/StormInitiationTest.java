package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

public class StormInitiationTest {

    @Test
    public void autoSpawnPrefersAHighLiftCandidate() {
        WeatherSimulation simulation = new WeatherSimulation(
            31L,
            SimulationConfig.builder()
                .autoSpawn(true)
                .initialSpawnDelaySeconds(0.0D)
                .spawnRadiusBlocks(512.0D)
                .build(),
            new LiftBiasedEnvironment());

        simulation.tickSeconds(1.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));

        assertEquals(
            1,
            simulation.field()
                .size());
        assertTrue(
            simulation.field()
                .storms()
                .get(0)
                .x() < 0.0D);
    }

    @Test
    public void stormClimateEnvironmentExposesFrontLift() {
        StormClimateRuntime runtime = new StormClimateRuntime(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
            new com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock(7.0D),
            new com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource(),
            new ClimateStormEnvironment.WorldTimeSupplier() {

                @Override
                public long nowTicks() {
                    return 0L;
                }
            });
        runtime.addColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D);

        assertTrue(
            runtime.environment()
                .frontLiftAt(100.0D, 0.0D, 0.0D) > 0.0D);
    }

    private static final class LiftBiasedEnvironment implements StormEnvironment {

        @Override
        public double windXMps(double x, double z, double timeSeconds) {
            return 0.0D;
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
            return 0.5D;
        }

        @Override
        public double frontLiftAt(double x, double z, double timeSeconds) {
            return x < 0.0D ? 1.0D : 0.0D;
        }
    }
}
