package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormMoistureFeedbackTest {

    @Test
    public void activeStormConsumesEnvironmentalMoisture() {
        RecordingEnvironment environment = new RecordingEnvironment();
        WeatherSimulation simulation = new WeatherSimulation(
            51L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            environment);

        simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.tickSeconds(10.0D);

        assertTrue(environment.consumed > 0.0D);
    }

    private static final class RecordingEnvironment implements StormEnvironment {

        private double consumed;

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
            return 0.6D;
        }

        @Override
        public void consumeMoistureAt(double x, double z, double timeSeconds, double amount) {
            if (amount > 0.0D) consumed += amount;
        }
    }
}
