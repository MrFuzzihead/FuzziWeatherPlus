package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateModeTest {

    @Test
    public void simpleModeIgnoresAdvancedAnomalies() {
        FrontField fronts = new FrontField();
        fronts.add(new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 8.0D, 0.0D, 0.0D));
        AirMassField airMasses = new AirMassField();
        airMasses.add(new AirMass(1L, AirMassType.TROPICAL_MARITIME, 0.0D, 0.0D, 200.0D, 0.0D, 0.0D));
        PressureField pressure = new PressureField();
        pressure.add(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 200.0D, -8.0D, 0.0D, 0.0D));
        MoistureGrid moisture = new MoistureGrid(0.0D, 0.0D, 8, 8, 16.0D, 0.1D);
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);
        ClimateSource source = new ConstantClimateSource(0.5D, 0.8D, 64.0D);

        ClimateProvider simple = new ClimateProvider(
            source,
            config,
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            fronts,
            airMasses,
            pressure,
            moisture,
            ClimateMode.SIMPLE);
        ClimateProvider simulation = new ClimateProvider(
            source,
            config,
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            fronts,
            airMasses,
            pressure,
            moisture,
            ClimateMode.SIMULATION);

        ClimateSample simpleSample = simple.sample(0.0D, 0.0D, 0L);
        ClimateSample simulationSample = simulation.sample(0.0D, 0.0D, 0L);

        assertEquals(10.0D, simpleSample.temperatureCelsius, 1.0E-9D);
        assertEquals(0.8D, simpleSample.relativeHumidity, 1.0E-9D);
        assertTrue(simulationSample.temperatureCelsius != simpleSample.temperatureCelsius);
        assertTrue(simulationSample.relativeHumidity != simpleSample.relativeHumidity);
    }

    @Test
    public void defaultModeIsSimulation() {
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            ClimateConfig.defaults(),
            new SeasonClock(7.0D));

        assertEquals(ClimateMode.SIMULATION, provider.mode());
    }
}
