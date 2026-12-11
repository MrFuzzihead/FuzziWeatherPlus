package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateGustFrontTest {

    @Test
    public void gustFrontSharpensTheColdPoolEdge() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D));
        ClimateProvider withGust = provider(pools, new ColdPoolFrontSource(pools, 40.0D));
        ClimateProvider withoutGust = provider(pools, null);

        ClimateSample edge = withGust.sample(100.0D, 0.0D, 0L);
        ClimateSample edgeWithout = withoutGust.sample(100.0D, 0.0D, 0L);

        assertTrue(edge.temperatureCelsius < edgeWithout.temperatureCelsius - 1.0D);
        assertTrue(edge.relativeHumidity > edgeWithout.relativeHumidity);
        assertTrue(edge.pressureHpa > edgeWithout.pressureHpa);
        assertTrue(edge.lift01 > 0.0D);
        assertTrue(edge.instability01 > edgeWithout.instability01);
        assertTrue(Math.abs(edge.windXMps - edgeWithout.windXMps) > 1.0D);
    }

    @Test
    public void gustFrontDoesNotCoolThePoolCenterAgain() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D));
        ClimateProvider withGust = provider(pools, new ColdPoolFrontSource(pools, 40.0D));
        ClimateProvider withoutGust = provider(pools, null);

        assertTrue(
            Math.abs(
                withGust.sample(0.0D, 0.0D, 0L).temperatureCelsius
                    - withoutGust.sample(0.0D, 0.0D, 0L).temperatureCelsius)
                < 1.0E-9D);
    }

    private static ClimateProvider provider(ColdPoolField pools, FrontSource fronts) {
        return new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
            new SeasonClock(7.0D),
            new SinusoidalWindSource(),
            fronts,
            null,
            null,
            null,
            ClimateMode.SIMULATION,
            pools);
    }
}
