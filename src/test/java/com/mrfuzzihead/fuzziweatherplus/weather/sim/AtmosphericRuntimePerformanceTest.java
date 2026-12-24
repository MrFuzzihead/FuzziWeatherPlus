package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

/** Loose guard for the full M2 assembly: twelve storms, fronts, pressure and the moisture grid. */
public class AtmosphericRuntimePerformanceTest {

    @Test
    public void cappedFullFieldRuntimeStaysInsideALooseBudget() {
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                99L,
                new ConstantClimateSource(0.6D, 0.7D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(12)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .maxStepSeconds(1.0D)
            .build();

        for (int i = 0; i < 12; i++) {
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, i * 1200.0D, 0.0D);
        }

        long start = System.nanoTime();
        runtime.advance(300.0D);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertEquals(
            12,
            runtime.simulation()
                .field()
                .size());
        assertTrue("300s with 12 storms and a moisture grid took " + elapsedMs + "ms", elapsedMs < 10_000L);
        assertTrue(Double.isFinite(runtime.sample(0.0D, 0.0D).temperatureCelsius));
    }

    @Test
    public void organizedModesStayInsideTheTwelveStormBudget() {
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                100L,
                new ConstantClimateSource(0.7D, 0.8D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(12)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .maxStepSeconds(1.0D)
            .build();

        StormMode[] modes = new StormMode[] { StormMode.SINGLE_CELL, StormMode.MULTICELL, StormMode.SQUALL_LINE,
            StormMode.BOW_ECHO, StormMode.MCS, StormMode.SUPERCELL };
        for (int i = 0; i < 12; i++) {
            runtime.spawnMatureStorm(modes[i % modes.length], i * 900.0D, 0.0D);
        }

        long start = System.nanoTime();
        runtime.advance(300.0D);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertEquals(
            12,
            runtime.simulation()
                .field()
                .size());
        assertTrue("12 organized storms took " + elapsedMs + "ms", elapsedMs < 15_000L);
        for (Storm storm : runtime.simulation()
            .field()
            .storms()) {
            assertTrue(Double.isFinite(storm.radiusMeters()));
            assertTrue(Double.isFinite(storm.intensity()));
        }
    }

    private static WindSource zeroWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }
}
