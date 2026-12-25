package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class WeatherAppOptionsTest {

    @Test
    public void defaultsAreDeterministic() {
        WeatherAppOptions options = WeatherAppOptions.parse(new String[0]);
        assertEquals("synoptic", options.preset());
        assertEquals(42L, options.seed());
        assertEquals(0.0D, options.x(), 0.0D);
        assertEquals(0.0D, options.z(), 0.0D);
        assertEquals(WeatherAppPreset.SYNOPTIC.defaultDurationSeconds(), options.durationSeconds());
        assertEquals(5, options.stepSeconds());
        assertEquals(1800.0D, options.horizonSeconds(), 0.0D);
        assertEquals(WeatherAppOptions.Timeline.HOURLY, options.timeline());
        assertEquals(3600L, options.slotSeconds());
        assertEquals(WeatherAppOptions.OutputFormat.TEXT, options.format());
        assertEquals(WeatherAppOptions.DEFAULT_OUTPUT, options.output());
        assertTrue(
            options.overrides()
                .isEmpty());
        assertFalse(options.hasPause());
        assertFalse(options.help());
        assertFalse(options.listPresets());
    }

    @Test
    public void supportsBothFlagSyntaxesAndPositionShortcuts() {
        WeatherAppOptions a = WeatherAppOptions.parse(
            new String[] { "--preset", "baseline", "--seed=7", "--position=-12.5,33.25", "--duration", "90",
                "--step=10", "--horizon", "600", "--timeline=daily", "--format", "all", "--output", "out/dir" });
        assertEquals("baseline", a.preset());
        assertEquals(7L, a.seed());
        assertEquals(-12.5D, a.x(), 0.0D);
        assertEquals(33.25D, a.z(), 0.0D);
        assertEquals(90L, a.durationSeconds());
        assertEquals(10, a.stepSeconds());
        assertEquals(600.0D, a.horizonSeconds(), 0.0D);
        assertEquals(WeatherAppOptions.Timeline.DAILY, a.timeline());
        assertEquals(86400L, a.slotSeconds());
        assertEquals(WeatherAppOptions.OutputFormat.ALL, a.format());
        assertEquals("out/dir", a.output());

        WeatherAppOptions b = WeatherAppOptions
            .parse(new String[] { "--x", "10", "--z=-4.5", "--timeline=none", "--slot-seconds=15" });
        assertEquals(10.0D, b.x(), 0.0D);
        assertEquals(-4.5D, b.z(), 0.0D);
        assertEquals(WeatherAppOptions.Timeline.NONE, b.timeline());
        assertEquals(15L, b.slotSeconds());
    }

    @Test
    public void supportsPresetsAndRepeatableOverrides() {
        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset", "SMOKE", "--set", "jet.peakSpeedMps=40", "--set=weather.temperatureUnit=CELSIUS",
                "storm.maxStorms=3", "--set", "jet.peakSpeedMps=44" });
        assertEquals("smoke", options.preset());
        assertEquals(WeatherAppPreset.SMOKE, options.presetDefinition());
        assertEquals(120L, options.durationSeconds());
        assertEquals(
            "44",
            options.overrides()
                .get("jet.peakSpeedMps"));
        assertEquals(
            "CELSIUS",
            options.overrides()
                .get("weather.temperatureUnit"));
        assertEquals(
            "3",
            options.overrides()
                .get("storm.maxStorms"));
        assertEquals(
            3,
            options.overrides()
                .size());
    }

    @Test
    public void pauseAndResumeMustBePairedAndOrdered() {
        WeatherAppOptions options = WeatherAppOptions.parse(new String[] { "--pause-at=30", "--resume-at=90" });
        assertTrue(options.hasPause());
        assertEquals(Long.valueOf(30L), options.pauseAtSeconds());
        assertEquals(Long.valueOf(90L), options.resumeAtSeconds());

        expectIllegal(new String[] { "--pause-at=30" });
        expectIllegal(new String[] { "--resume-at=30" });
        expectIllegal(new String[] { "--pause-at=30", "--resume-at=30" });
        expectIllegal(new String[] { "--pause-at=40", "--resume-at=30" });
        expectIllegal(new String[] { "--pause-at=-1", "--resume-at=30" });
    }

    @Test
    public void rejectsMalformedAndOutOfRangeArguments() {
        expectIllegal(new String[] { "--unknown=1" });
        expectIllegal(new String[] { "--unknown" });
        expectIllegal(new String[] { "--set" });
        expectIllegal(new String[] { "--set=jet.unknownThing=1" });
        expectIllegal(new String[] { "jet.unknownThing=1" });
        expectIllegal(new String[] { "--set", "jet.peakSpeedMps=not-a-number" });
        expectIllegal(new String[] { "--set", "jet.peakSpeedMps=121" });
        expectIllegal(new String[] { "--set", "jet.peakSpeedMps=-1" });
        expectIllegal(new String[] { "--set", "jet.southernHemisphere=maybe" });
        expectIllegal(new String[] { "--set", "weather.mode=FAST" });
        expectIllegal(new String[] { "--set", "tornado.tornadoesEnabled=yes" });
        expectIllegal(new String[] { "--preset=nope" });
        expectIllegal(new String[] { "--duration=0" });
        expectIllegal(new String[] { "--duration=1.5" });
        expectIllegal(new String[] { "--step=0" });
        expectIllegal(new String[] { "--step=2.5" });
        expectIllegal(new String[] { "--horizon=0" });
        expectIllegal(new String[] { "--horizon=NaN" });
        expectIllegal(new String[] { "--position=1" });
        expectIllegal(new String[] { "--position=1,2,3" });
        expectIllegal(new String[] { "--position=1,NaN" });
        expectIllegal(new String[] { "--timeline=weekly" });
        expectIllegal(new String[] { "--format=xml" });
        expectIllegal(new String[] { "--slot-seconds=0" });
        expectIllegal(new String[] { "--output=" });
        expectIllegal(
            new String[] { "--set", "weather.minTemperatureCelsius=50", "--set", "weather.maxTemperatureCelsius=40" });
        expectIllegal(new String[] { "--duration=60", "--pause-at=60", "--resume-at=90" });
        expectIllegal(new String[] { "--duration=60", "--pause-at=120", "--resume-at=180" });
        expectIllegal(new String[] { "--duration=60", "--pause-at=20", "--resume-at=61" });
        expectIllegal(new String[] { "--set", "surface.latentFraction=1" });
        expectIllegal(new String[] { "--set", "terrain.maxElevationMeters=100000" });
    }

    @Test
    public void direction360CanonicalizesToZeroLikeTheRuntime() {
        WeatherAppOptions options = WeatherAppOptions.parse(new String[] { "--set", "jet.directionDegrees=360" });
        assertEquals(
            "0",
            options.overrides()
                .get("jet.directionDegrees"));
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertEquals("0", effective.effectiveValue("jet.directionDegrees"));
        assertEquals(0.0D, effective.jetConfig().directionDegrees, 0.0D);
    }

    @Test
    public void helpAndListPresetsParseWithoutRuntimeSettings() {
        WeatherAppOptions help = WeatherAppOptions.parse(new String[] { "--help" });
        assertTrue(help.help());
        WeatherAppOptions list = WeatherAppOptions.parse(new String[] { "--list-presets" });
        assertTrue(list.listPresets());
        assertNotNull(WeatherAppPreset.parse("tornado"));
    }

    @Test
    public void seasonalPresetDefaultsMeetSeasonalRequirements() {
        WeatherAppOptions options = WeatherAppOptions.parse(new String[] { "--preset=seasonal" });
        assertTrue(options.durationSeconds() >= 7200L);
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertEquals("1", effective.effectiveValue("weather.daysPerSeason"));
        assertEquals("0.45", effective.effectiveValue("jet.seasonalAmplitude"));
    }

    private static void expectIllegal(String[] args) {
        try {
            WeatherAppOptions.parse(args);
            fail("Expected IllegalArgumentException for args");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }
}
