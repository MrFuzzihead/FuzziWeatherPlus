package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeasonTrackerTest {

    @Test
    public void deterministicTimeMappingExposesIndexNameProgressYearHemisphereAndSmoothPhase() {
        SeasonTracker tracker = new SeasonTracker(7.0D, false);
        SeasonTracker.SeasonState start = tracker.sample(0L);
        assertEquals(Season.SPRING, start.season);
        assertEquals(0, start.seasonIndex);
        assertEquals("Spring", start.seasonName);
        assertEquals(0, start.yearIndex);
        assertEquals(0.0D, start.seasonProgress01, 0.0D);
        assertEquals(0.0D, start.yearFraction, 0.0D);
        assertEquals(0.0D, start.seasonalPhase01, 0.0D);
        assertEquals("NORTHERN", start.hemisphere);
        assertTrue(!start.southernHemisphere);

        long oneSeasonTicks = (long) (7.0D * ClimateConfig.WORLD_TICKS_PER_DAY);
        SeasonTracker.SeasonState summer = tracker.sample(oneSeasonTicks);
        assertEquals(Season.SUMMER, summer.season);
        assertEquals(1, summer.seasonIndex);
        assertEquals(0.0D, summer.seasonProgress01, 1.0E-9D);
        assertEquals(Math.PI * 0.5D, summer.seasonalPhase01 * Math.PI * 2.0D, 1.0E-9D);

        SeasonTracker.SeasonState midSeason = tracker.sample((long) (17.5D * ClimateConfig.WORLD_TICKS_PER_DAY));
        assertEquals("Fall", midSeason.seasonName);
        assertEquals(2, midSeason.seasonIndex);
        assertEquals(0.5D, midSeason.seasonProgress01, 1.0E-6D);
        assertTrue(midSeason.seasonalPhaseRadians > Math.PI && midSeason.seasonalPhaseRadians < Math.PI * 2.0D);

        SeasonTracker.SeasonState nextYear = tracker.sample((long) (29.75D * ClimateConfig.WORLD_TICKS_PER_DAY));
        assertEquals(1, nextYear.yearIndex);
        assertEquals(0.25D, nextYear.seasonProgress01, 1.0E-6D);
        assertEquals(nextYear.seasonalPhase01, nextYear.seasonalPhase01, 0.0D);
        assertTrue(nextYear.temperatureFactor > 0.0D);
        assertTrue(nextYear.humidityFactor > 0.0D);
    }

    @Test
    public void southernHemisphereShiftsSeasonsButKeepsYearCalendar() {
        SeasonTracker north = new SeasonTracker(7.0D, false);
        SeasonTracker south = new SeasonTracker(7.0D, true);
        long ticks = (long) (3.0D * ClimateConfig.WORLD_TICKS_PER_DAY);
        SeasonTracker.SeasonState n = north.sample(ticks);
        SeasonTracker.SeasonState s = south.sample(ticks);
        assertEquals("NORTHERN", n.hemisphere);
        assertEquals("SOUTHERN", s.hemisphere);
        assertEquals(n.yearIndex, s.yearIndex);
        assertEquals(n.yearFraction, s.yearFraction, 0.0D);
        assertEquals((n.seasonIndex + 2) % 4, s.seasonIndex);
        assertNotEquals(n.seasonName, s.seasonName);
        assertTrue(s.southernHemisphere);
        assertEquals(28.0D, south.daysPerYear(), 0.0D);
        assertEquals(7.0D, south.daysPerSeason(), 0.0D);
    }

    @Test
    public void snapshotAndDescribeAreStableAndCoreProviderExposesTracker() {
        SeasonTracker tracker = new SeasonTracker(10.0D, true);
        long ticks = 1234567L;
        SeasonTracker.Snapshot snapshot = tracker.snapshot(ticks);
        SeasonTracker.Snapshot repeat = tracker.snapshot(ticks);
        assertEquals(snapshot.seasonIndex, repeat.seasonIndex);
        assertEquals(snapshot.season, repeat.season);
        assertEquals(snapshot.seasonName(), repeat.seasonName());
        assertEquals(snapshot.seasonalPhase01, repeat.seasonalPhase01, 0.0D);
        assertEquals(snapshot.yearIndex, repeat.yearIndex);
        assertEquals(snapshot.hemisphere, repeat.hemisphere);
        assertTrue(
            tracker.describe(ticks)
                .contains("season="));
        assertTrue(
            tracker.describe(ticks)
                .contains("hemisphere=SOUTHERN"));

        ClimateConfig config = new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            true);
        ClimateProvider provider = new ClimateProvider(
            new ConstantClimateSource(0.5D, 0.5D, 64.0D),
            config,
            new SeasonClock(7.0D));
        assertEquals(
            provider.seasonTracker()
                .sample(ticks).season,
            provider.seasonState(ticks).season);
        assertEquals(
            28.0D,
            provider.seasonTracker()
                .daysPerYear(),
            0.0D);
    }
}
