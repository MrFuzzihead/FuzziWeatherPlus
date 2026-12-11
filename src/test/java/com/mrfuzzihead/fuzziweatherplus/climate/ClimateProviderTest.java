package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateProviderTest {

    @Test
    public void baselineTemperatureAndHumidityComeFromTheSource() {
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D);
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.7D, 64.0D),
            config,
            new SeasonClock(7.0D));

        ClimateSample sample = provider.sample(0.0D, 0.0D, 0L);

        assertEquals(10.0D, sample.temperatureCelsius, 1.0E-9D);
        assertEquals(0.7D, sample.relativeHumidity, 1.0E-9D);
        assertEquals(64.0D, sample.elevationMeters, 1.0E-9D);
    }

    @Test
    public void elevationCoolsTheColumnWithTheLapseRate() {
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D);
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 100.0D),
            config,
            new SeasonClock(7.0D));

        ClimateSample sample = provider.sample(0.0D, 0.0D, 0L);

        assertEquals(10.0D - 36.0D * 0.0065D, sample.temperatureCelsius, 1.0E-9D);
    }

    @Test
    public void diurnalCycleAddsAContinuousDayNightOffset() {
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 4.0D, 0.0D, 7.0D);
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            config,
            new SeasonClock(7.0D));

        assertEquals(10.0D, provider.sample(0.0D, 0.0D, 0L).temperatureCelsius, 1.0E-9D);
        assertEquals(14.0D, provider.sample(0.0D, 0.0D, 6000L).temperatureCelsius, 1.0E-9D);
        assertEquals(6.0D, provider.sample(0.0D, 0.0D, 18000L).temperatureCelsius, 1.0E-9D);
    }

    @Test
    public void seasonClockMapsSpringSummerAutumnWinter() {
        SeasonClock clock = new SeasonClock(7.0D);
        assertEquals(SeasonPhase.SPRING, clock.phase(0L));
        assertEquals(SeasonPhase.SUMMER, clock.phase(7L * 24000L));
        assertEquals(SeasonPhase.AUTUMN, clock.phase(14L * 24000L));
        assertEquals(SeasonPhase.WINTER, clock.phase(21L * 24000L));
    }

    @Test
    public void seasonClockOffsetsPeakInSummerAndDipInWinter() {
        SeasonClock clock = new SeasonClock(7.0D);
        assertEquals(0.0D, clock.temperatureOffsetCelsius(0L, 10.0D), 1.0E-9D);
        assertEquals(10.0D, clock.temperatureOffsetCelsius(7L * 24000L, 10.0D), 1.0E-9D);
        assertEquals(0.0D, clock.temperatureOffsetCelsius(14L * 24000L, 10.0D), 1.0E-9D);
        assertEquals(-10.0D, clock.temperatureOffsetCelsius(21L * 24000L, 10.0D), 1.0E-9D);
    }

    @Test
    public void seasonAmplitudeIsZeroByDefault() {
        ClimateConfig config = ClimateConfig.defaults();
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            config,
            new SeasonClock(config.daysPerSeason()));

        assertEquals(
            provider.sample(0.0D, 0.0D, 0L).temperatureCelsius,
            provider.sample(0.0D, 0.0D, 7L * 24000L).temperatureCelsius,
            1.0E-9D);
    }

    @Test
    public void simpleAndSimulationWithNoAdvancedSourcesAgree() {
        ClimateConfig config = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 0.0D, 7.0D);
        ConstantClimateSource source = new ConstantClimateSource(0.5D, 0.5D, 64.0D);
        ClimateProvider simple = new ClimateProvider(source, config, new SeasonClock(7.0D), ClimateMode.SIMPLE);
        ClimateProvider simulation = new ClimateProvider(source, config, new SeasonClock(7.0D), ClimateMode.SIMULATION);

        assertEquals(
            simple.sample(0.0D, 0.0D, 6000L).temperatureCelsius,
            simulation.sample(0.0D, 0.0D, 6000L).temperatureCelsius,
            0.0D);
        assertEquals(
            simple.sample(0.0D, 0.0D, 6000L).relativeHumidity,
            simulation.sample(0.0D, 0.0D, 6000L).relativeHumidity,
            0.0D);
    }

    @Test
    public void normalizedTemperatureIsClamped() {
        assertTrue(new ClimateSample(-100.0D, -1.0D, 2.0D, 0.0D).normalizedTemperature == 0.0D);
        assertTrue(new ClimateSample(100.0D, 2.0D, -1.0D, 0.0D).normalizedTemperature == 1.0D);
    }
}
