package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateFrontTest {

    @Test
    public void frontAnomalyChangesClimateSampleAndHumidity() {
        FrontField fronts = new FrontField();
        fronts.add(new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, -0.2D, 4.0D, 0.0D, 0.0D));
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            fronts);

        ClimateSample coldSide = provider.sample(0.0D, 100.0D, 0L);
        ClimateSample warmSide = provider.sample(0.0D, -100.0D, 0L);

        assertEquals(0.0D, coldSide.temperatureCelsius, 1.0E-9D);
        assertEquals(10.0D, warmSide.temperatureCelsius, 1.0E-9D);
        assertTrue(coldSide.relativeHumidity < warmSide.relativeHumidity);
        assertTrue(coldSide.pressureHpa > warmSide.pressureHpa);
    }
}
