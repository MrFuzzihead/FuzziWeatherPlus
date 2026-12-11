package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormModeSelector;

public class ClimateTuningTest {

    @Test
    public void defaultsMatchTheCoreModel() {
        ClimateTuning tuning = ClimateTuning.defaults();
        assertEquals(0.25D, tuning.storm.instabilitySpawnBias, 1.0E-9D);
        assertEquals(0.05D, tuning.storm.entrainmentFractionPerKm, 1.0E-9D);
        assertEquals(0.12D, tuning.storm.outflowCutoffMoisturePerSecond, 1.0E-9D);
        assertEquals(0.5D, tuning.storm.outflowCollapseThreshold01, 1.0E-9D);
        assertEquals(90.0D, tuning.storm.outflowCollapseSeconds, 1.0E-9D);
        assertEquals(500.0D, tuning.storm.singleMaxCapeJPerKg, 1.0E-9D);
        assertEquals(50.0D, tuning.front.defaultWidthMeters, 1.0E-9D);
        assertEquals(48.0D, tuning.front.gustFrontWidthMeters, 1.0E-9D);
        assertEquals(0.8D, tuning.front.gustFrontLiftFraction, 1.0E-9D);
        assertEquals(12.0D, tuning.front.gustFrontWindMps, 1.0E-9D);
        assertEquals(32.0D, tuning.pressure.sampleStepMeters, 1.0E-9D);
        assertEquals(600.0D, tuning.moisture.sourceRelaxationSeconds, 1.0E-9D);
    }

    @Test
    public void customStormThresholdsReachTheModeSelector() {
        ClimateTuning.Storm storm = new ClimateTuning.Storm(
            0.1D,
            0.2D,
            0.1D,
            100.0D,
            200.0D,
            5.0D,
            300.0D,
            6.0D,
            -4.0D,
            0.4D,
            0.05D,
            1.0D,
            0.12D,
            0.5D,
            90.0D);
        assertEquals(
            com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode.SINGLE_CELL,
            StormModeSelector.select(150.0D, 0.0D, storm));
        assertEquals(
            com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode.SUPERCELL,
            StormModeSelector.select(350.0D, 7.0D, storm));
    }
}
