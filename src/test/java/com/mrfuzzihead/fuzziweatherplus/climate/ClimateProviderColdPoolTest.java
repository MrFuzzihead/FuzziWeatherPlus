package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ClimateProviderColdPoolTest {

    @Test
    public void stormOutflowCoolsAndMoistensTheSimulationSample() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.08D, 3.0D, 0.0D, 0.0D));
        ClimateProvider provider = provider(ClimateMode.SIMULATION, pools);

        ClimateSample center = provider.sample(0.0D, 0.0D, 0L);
        ClimateSample outside = provider.sample(500.0D, 0.0D, 0L);

        assertEquals(outside.temperatureCelsius - 8.0D, center.temperatureCelsius, 1.0E-9D);
        assertEquals(outside.relativeHumidity + 0.08D, center.relativeHumidity, 1.0E-9D);
        assertEquals(outside.pressureHpa + 3.0D, center.pressureHpa, 1.0E-9D);
    }

    @Test
    public void simpleModeIgnoresStormOutflow() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.08D, 3.0D, 0.0D, 0.0D));
        ClimateProvider provider = provider(ClimateMode.SIMPLE, pools);

        ClimateSample center = provider.sample(0.0D, 0.0D, 0L);

        assertEquals(10.0D, center.temperatureCelsius, 1.0E-9D);
        assertEquals(0.5D, center.relativeHumidity, 1.0E-9D);
    }

    private static ClimateProvider provider(ClimateMode mode, ColdPoolField pools) {
        return new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            null,
            null,
            null,
            null,
            mode,
            pools);
    }
}
