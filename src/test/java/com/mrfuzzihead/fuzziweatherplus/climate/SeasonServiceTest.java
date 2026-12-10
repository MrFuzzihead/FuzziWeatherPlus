package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeasonServiceTest {

    @Test
    public void northernHemisphereFollowsSpringSummerAutumnWinter() {
        SeasonService service = new SeasonService(new SeasonClock(7.0D), 10.0D, 0.0D, false);

        assertEquals(SeasonPhase.SPRING, service.sample(0L).phase);
        assertEquals(SeasonPhase.SUMMER, service.sample(7L * 24000L).phase);
        assertEquals(SeasonPhase.AUTUMN, service.sample(14L * 24000L).phase);
        assertEquals(SeasonPhase.WINTER, service.sample(21L * 24000L).phase);
        assertEquals(10.0D, service.sample(7L * 24000L).temperatureOffsetCelsius, 1.0E-9D);
    }

    @Test
    public void southernHemisphereIsSixMonthsOutOfPhase() {
        SeasonService northern = new SeasonService(new SeasonClock(7.0D), 10.0D, 0.0D, false);
        SeasonService southern = new SeasonService(new SeasonClock(7.0D), 10.0D, 0.0D, true);

        assertEquals(SeasonPhase.SUMMER, northern.sample(7L * 24000L).phase);
        assertEquals(SeasonPhase.WINTER, southern.sample(7L * 24000L).phase);
        assertTrue(northern.sample(7L * 24000L).temperatureOffsetCelsius > 0.0D);
        assertTrue(southern.sample(7L * 24000L).temperatureOffsetCelsius < 0.0D);
    }

    @Test
    public void humidityAmplitudeIsApplied() {
        SeasonService service = new SeasonService(new SeasonClock(7.0D), 0.0D, 0.2D, false);
        assertEquals(0.2D, service.sample(0L).humidityOffset, 1.0E-9D);
        assertEquals(0.0D, service.sample(7L * 24000L).humidityOffset, 1.0E-9D);
    }
}
