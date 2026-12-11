package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;

public class ConvectiveStormEnvironmentTest {

    @Test
    public void strongCapeAndShearSelectSupercell() {
        StormMode mode = environment(ClimateMode.SIMULATION).preferredStormMode(0.0D, 0.0D, 0.0D);
        assertEquals(StormMode.SUPERCELL, mode);
    }

    @Test
    public void customEntrainmentReachesTheSoundingDiagnostics() {
        ClimateTuning.Storm tuning = new ClimateTuning.Storm(
            0.25D,
            0.5D,
            0.5D,
            500.0D,
            700.0D,
            15.0D,
            1200.0D,
            20.0D,
            -6.0D,
            0.5D,
            0.08D,
            1.5D,
            0.12D,
            0.5D,
            90.0D);
        ConvectiveStormEnvironment environment = new ConvectiveStormEnvironment(
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D),
            profile(),
            ClimateMode.SIMULATION,
            tuning);

        assertEquals(0.5D, environment.diagnostics().entrainmentFractionPerKm, 0.0D);
    }

    @Test
    public void simpleModeForcesASingleCellEvenWithStrongSounding() {
        ConvectiveStormEnvironment environment = environment(ClimateMode.SIMPLE);
        assertEquals(StormMode.SINGLE_CELL, environment.preferredStormMode(0.0D, 0.0D, 0.0D));
        assertTrue(environment.capeJPerKg(0.0D, 0.0D, 0.0D) > 0.0D);
    }

    private static ConvectiveStormEnvironment environment(ClimateMode mode) {
        return new ConvectiveStormEnvironment(
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D, 0.5D, 0.3D),
            profile(),
            mode);
    }

    private static AtmosphericProfile profile() {
        return new AtmosphericProfile(
            Arrays.asList(
                new AtmosphericLevel(0.0D, 30.0D, 26.0D, 1000.0D, 0.0D, 0.0D),
                new AtmosphericLevel(1000.0D, 18.0D, 12.0D, 900.0D, 10.0D, 0.0D),
                new AtmosphericLevel(3000.0D, 0.0D, -5.0D, 700.0D, 20.0D, 0.0D),
                new AtmosphericLevel(6000.0D, -30.0D, -40.0D, 500.0D, 30.0D, 0.0D)));
    }
}
