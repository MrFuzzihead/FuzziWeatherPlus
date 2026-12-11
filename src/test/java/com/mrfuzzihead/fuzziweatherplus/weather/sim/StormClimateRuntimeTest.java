package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;

public class StormClimateRuntimeTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);
    private static final SimulationConfig SIMULATION = SimulationConfig.builder()
        .autoSpawn(false)
        .build();

    @Test
    public void gustFrontRaisesEnvironmentalInstabilityAtThePoolEdge() {
        StormClimateRuntime runtime = runtime(ClimateMode.SIMULATION);
        runtime.addColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D);

        double edge = runtime.environment()
            .instabilityAt(100.0D, 0.0D, 0.0D);
        double outside = runtime.environment()
            .instabilityAt(1000.0D, 0.0D, 0.0D);
        ClimateSample sample = runtime.sample(100.0D, 0.0D, 0L);

        assertTrue(sample.lift01 > 0.0D);
        assertTrue(edge > outside);
        assertTrue(
            Math.abs(
                runtime.environment()
                    .windXMps(100.0D, 0.0D, 0.0D)
                    - runtime.environment()
                        .windXMps(1000.0D, 0.0D, 0.0D))
                > 1.0D);
    }

    @Test
    public void gustFrontBiasesStormSpawnAtThePoolEdge() {
        StormClimateRuntime baseline = runtime(ClimateMode.SIMULATION);
        StormClimateRuntime boosted = runtime(ClimateMode.SIMULATION);
        boosted.addColdPool(99L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D);

        Storm plain = baseline.simulation()
            .spawnStorm(StormMode.SINGLE_CELL, 100.0D, 0.0D);
        Storm lifted = boosted.simulation()
            .spawnStorm(StormMode.SINGLE_CELL, 100.0D, 0.0D);

        assertTrue(lifted.lifetimeSeconds() > plain.lifetimeSeconds());
        assertTrue(lifted.peakIntensity() > plain.peakIntensity());
    }

    @Test
    public void simpleModeIgnoresGustFrontAndColdPoolAtTheEdge() {
        StormClimateRuntime runtime = runtime(ClimateMode.SIMPLE);
        runtime.addColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D);

        double edge = runtime.environment()
            .instabilityAt(100.0D, 0.0D, 0.0D);
        double outside = runtime.environment()
            .instabilityAt(1000.0D, 0.0D, 0.0D);

        assertEquals(outside, edge, 0.0D);
        assertEquals(0.0D, runtime.sample(100.0D, 0.0D, 0L).lift01, 0.0D);
    }

    private static StormClimateRuntime runtime(ClimateMode mode) {
        return new StormClimateRuntime(
            42L,
            SIMULATION,
            CLIMATE,
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            mode,
            ClimateTuning.defaults(),
            new ClimateStormEnvironment.WorldTimeSupplier() {

                @Override
                public long nowTicks() {
                    return 0L;
                }
            });
    }
}
