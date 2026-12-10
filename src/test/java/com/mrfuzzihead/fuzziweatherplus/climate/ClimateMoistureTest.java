package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ClimateMoistureTest {

    @Test
    public void climateProviderUsesTheMoistureGridAsItsHumiditySource() {
        MoistureGrid grid = new MoistureGrid(0.0D, 0.0D, 8, 8, 16.0D, 0.25D);
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.9D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            null,
            null,
            null,
            grid);

        assertEquals(0.25D, provider.sample(64.0D, 64.0D, 0L).relativeHumidity, 1.0E-9D);
    }
}
