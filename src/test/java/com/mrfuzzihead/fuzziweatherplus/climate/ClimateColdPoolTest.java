package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateColdPoolTest {

    @Test
    public void coldPoolCanCoolATemperateColumn() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 200.0D, -12.0D, 0.1D, 0.0D, 0.0D, 0.0D));
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            null,
            pools,
            null);

        ClimateSample sample = provider.sample(0.0D, 0.0D, 0L);

        assertTrue(sample.temperatureCelsius < 0.0D);
        assertTrue(sample.relativeHumidity > 0.5D);
    }
}
