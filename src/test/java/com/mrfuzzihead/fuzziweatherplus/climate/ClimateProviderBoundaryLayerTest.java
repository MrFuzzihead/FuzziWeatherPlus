package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ClimateProviderBoundaryLayerTest {

    @Test
    public void providerAppliesTheOptionalBoundaryLayer() {
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);
        ClimateProvider without = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            config,
            new SeasonClock(7.0D));
        ClimateProvider with = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            config,
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            null,
            null,
            null,
            null,
            ClimateMode.SIMULATION,
            null,
            new BoundaryLayer(4.0D, 2.0D, 0.2D, 0.0D, 0.0D, 0.0D, 64.0D));

        ClimateSample plain = without.sample(0.0D, 0.0D, 6000L);
        ClimateSample layered = with.sample(0.0D, 0.0D, 6000L);

        assertEquals(plain.temperatureCelsius + 4.0D, layered.temperatureCelsius, 1.0E-9D);
        assertEquals(plain.windXMps * 0.8D, layered.windXMps, 1.0E-9D);
    }
}
