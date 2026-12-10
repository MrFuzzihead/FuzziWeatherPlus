package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateAnomalyTest {

    @Test
    public void airMassAndPressureAnomaliesReachClimateSample() {
        AirMassField airMasses = new AirMassField();
        airMasses.add(new AirMass(1L, AirMassType.TROPICAL_MARITIME, 0.0D, 0.0D, 200.0D, 0.0D, 0.0D));
        PressureField pressure = new PressureField();
        pressure.add(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 200.0D, -8.0D, 0.0D, 0.0D));
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            null,
            airMasses,
            pressure);

        ClimateSample sample = provider.sample(0.0D, 0.0D, 0L);

        assertTrue(sample.temperatureCelsius > 10.0D);
        assertTrue(sample.relativeHumidity > 0.5D);
        assertTrue(sample.pressureHpa < 1013.0D);
    }
}
