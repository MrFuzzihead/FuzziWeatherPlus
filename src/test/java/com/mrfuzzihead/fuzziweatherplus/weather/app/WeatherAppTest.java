package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;

public class WeatherAppTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void fixedSeedOutputIsByteStable() {
        String[] args = { "--preset=smoke", "--seed=123", "--position=10,-20", "--duration=20", "--step=5",
            "--format=all" };
        WeatherAppReport first = WeatherApp.buildReport(WeatherAppOptions.parse(args));
        WeatherAppReport second = WeatherApp.buildReport(WeatherAppOptions.parse(args));

        assertEquals(FORMATTER.toText(first), FORMATTER.toText(second));
        assertEquals(FORMATTER.toJson(first), FORMATTER.toJson(second));
        assertEquals(FORMATTER.toEffectiveConfigCsv(first), FORMATTER.toEffectiveConfigCsv(second));
        assertEquals(FORMATTER.toTimelineCsv(first), FORMATTER.toTimelineCsv(second));
        assertEquals(FORMATTER.toWindProfileCsv(first), FORMATTER.toWindProfileCsv(second));
        assertEquals(FORMATTER.toTracksCsv(first), FORMATTER.toTracksCsv(second));
    }

    @Test
    public void presetsSupplyVisiblyDifferentDeterministicDefaults() {
        Set<String> signatures = new HashSet<String>();
        for (WeatherAppPreset preset : WeatherAppPreset.values()) {
            WeatherAppEffectiveConfig config = new WeatherAppEffectiveConfig(
                preset,
                Collections.<String, String>emptyMap());
            signatures.add(
                preset.flagName() + "|"
                    + config.effectiveValue("jet.peakSpeedMps")
                    + "|"
                    + config.effectiveValue("jet.seasonalAmplitude")
                    + "|"
                    + config.effectiveValue("weather.daysPerSeason")
                    + "|"
                    + config.effectiveValue("weather.sourceNormalizedTemperature")
                    + "|"
                    + config.effectiveValue("tornado.tornadoGenesisForcingThreshold"));
        }
        assertEquals(WeatherAppPreset.values().length, signatures.size());

        WeatherAppEffectiveConfig baseline = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            Collections.<String, String>emptyMap());
        WeatherAppEffectiveConfig synoptic = new WeatherAppEffectiveConfig(
            WeatherAppPreset.SYNOPTIC,
            Collections.<String, String>emptyMap());
        WeatherAppEffectiveConfig seasonal = new WeatherAppEffectiveConfig(
            WeatherAppPreset.SEASONAL,
            Collections.<String, String>emptyMap());
        WeatherAppEffectiveConfig supercell = new WeatherAppEffectiveConfig(
            WeatherAppPreset.SUPERCELL,
            Collections.<String, String>emptyMap());
        WeatherAppEffectiveConfig tornado = new WeatherAppEffectiveConfig(
            WeatherAppPreset.TORNADO,
            Collections.<String, String>emptyMap());

        assertEquals("24", baseline.effectiveValue("jet.peakSpeedMps"));
        assertEquals("55", synoptic.effectiveValue("jet.peakSpeedMps"));
        assertEquals("0.45", seasonal.effectiveValue("jet.seasonalAmplitude"));
        assertEquals("1", seasonal.effectiveValue("weather.daysPerSeason"));
        assertTrue(
            Double.parseDouble(supercell.effectiveValue("weather.sourceNormalizedTemperature"))
                > Double.parseDouble(baseline.effectiveValue("weather.sourceNormalizedTemperature")));
        assertTrue(
            Double.parseDouble(tornado.effectiveValue("tornado.tornadoGenesisForcingThreshold"))
                < Double.parseDouble(supercell.effectiveValue("tornado.tornadoGenesisForcingThreshold")));

        WeatherAppReport baselineReport = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=baseline", "--duration=15" }));
        WeatherAppReport synopticReport = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=synoptic", "--duration=15" }));
        assertNotEquals(
            baselineReport.current().temperatureCelsius,
            synopticReport.current().temperatureCelsius,
            1.0E-6D);
        assertNotEquals(
            baselineReport.jet().effectivePeakSpeedMps,
            synopticReport.jet().effectivePeakSpeedMps,
            1.0E-6D);
    }

    @Test
    public void effectiveConfigTracksDefaultPresetAndOverrideProvenance() {
        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset=baseline", "--set", "jet.peakSpeedMps=40", "--set",
                "weather.temperatureUnit=CELSIUS" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());

        WeatherAppEffectiveConfig.Row direction = row(effective, "jet.directionDegrees");
        assertEquals("default", direction.source());
        assertEquals("90", direction.effectiveValue());
        assertEquals("90", direction.defaultValue());
        assertEquals("90", direction.presetValue());

        WeatherAppEffectiveConfig.Row autoSpawn = row(effective, "storm.autoSpawn");
        assertEquals("preset", autoSpawn.source());
        assertEquals("false", autoSpawn.effectiveValue());
        assertEquals("true", autoSpawn.defaultValue());
        assertEquals("false", autoSpawn.presetValue());

        WeatherAppEffectiveConfig.Row peak = row(effective, "jet.peakSpeedMps");
        assertEquals("override", peak.source());
        assertEquals("40", peak.effectiveValue());
        assertEquals("24", peak.defaultValue());
        assertEquals("24", peak.presetValue());
        assertNotNull(peak.unit());
        assertNotNull(peak.range());
        assertNotNull(peak.description());

        assertEquals("CELSIUS", row(effective, "weather.temperatureUnit").effectiveValue());
        assertEquals("override", row(effective, "weather.temperatureUnit").source());

        // Insertion order is deterministic across registry runs.
        assertEquals(
            effective.rows()
                .get(0)
                .key(),
            new WeatherAppEffectiveConfig(options.presetDefinition(), options.overrides()).rows()
                .get(0)
                .key());
        assertTrue(
            effective.rows()
                .size() >= 70);
    }

    @Test
    public void overridesChangeOutputAndSeedSynopticCanBeDisabled() {
        WeatherAppReport base = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=15" }));
        WeatherAppReport changed = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=smoke", "--duration=15", "--set", "jet.peakSpeedMps=80", "--set",
                    "weather.minTemperatureCelsius=-30" }));
        String baseJson = FORMATTER.toJson(base);
        String changedJson = FORMATTER.toJson(changed);
        assertNotEquals(baseJson, changedJson);
        assertTrue(changedJson.contains("\"effectiveValue\": \"80\""));
        assertTrue(
            FORMATTER.toEffectiveConfigCsv(changed)
                .contains("jet.peakSpeedMps,80,"));

        WeatherAppReport noFields = WeatherApp.buildReport(
            WeatherAppOptions
                .parse(new String[] { "--preset=smoke", "--duration=10", "--set", "weather.seedSynoptic=false" }));
        assertTrue(
            noFields.pressureSystems()
                .isEmpty());
        assertTrue(
            noFields.fronts()
                .isEmpty());
        assertTrue(
            FORMATTER.toText(noFields)
                .contains("synoptic fields were not seeded"));
    }

    @Test
    public void jsonAndTextNeverContainNonFiniteNumbers() {
        WeatherAppReport report = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=20" }));
        String json = FORMATTER.toJson(report);
        assertTrue(json.startsWith("{\n"));
        assertTrue(json.endsWith("}\n"));
        assertTrue(json.contains("\"schemaVersion\": \"" + WeatherAppFormatter.SCHEMA_VERSION + "\""));
        assertTrue(json.contains("\"effectiveConfig\": ["));
        assertTrue(json.contains("\"current\": {"));
        assertTrue(json.contains("\"jet\": {"));
        assertTrue(json.contains("\"windProfile\": ["));
        assertTrue(json.contains("\"shear\": {"));
        assertTrue(json.contains("\"pressureSystems\": ["));
        assertTrue(json.contains("\"fronts\": ["));
        assertTrue(json.contains("\"storms\": ["));
        assertTrue(json.contains("\"tornadoes\": ["));
        assertTrue(json.contains("\"timeline\": ["));
        assertTrue(json.contains("\"outlook\": ["));
        assertTrue(json.contains("\"notes\": ["));
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));

        String text = FORMATTER.toText(report);
        assertFalse(text.contains("NaN"));
        assertFalse(text.contains("Infinity"));
        assertTrue(text.contains("FUZZIWEATHERPLUS WEATHER APP REPORT"));
    }

    @Test
    public void csvAndAllFormatsWriteFixedFilesAndHeaders() throws Exception {
        Path directory = Files.createTempDirectory("fuzzi-weather-app-all");
        try {
            WeatherAppReport report = WeatherApp.buildReport(
                WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=20", "--format=all" }));
            List<Path> written = FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(7, written.size());
            for (String name : new String[] { "report.txt", "weather-report.txt", "report.json", "effective-config.csv",
                "timeline.csv", "wind-profile.csv", "tracks.csv" }) {
                assertTrue("missing " + name, Files.exists(directory.resolve(name)));
            }
            String effectiveCsv = read(directory.resolve("effective-config.csv"));
            assertTrue(effectiveCsv.startsWith(WeatherAppFormatter.EFFECTIVE_CONFIG_HEADER + "\n"));
            assertTrue(effectiveCsv.contains("jet.peakSpeedMps"));
            String timelineCsv = read(directory.resolve("timeline.csv"));
            assertTrue(timelineCsv.startsWith(WeatherAppFormatter.TIMELINE_HEADER + "\n"));
            assertTrue(timelineCsv.split("\n").length >= 2);
            String windCsv = read(directory.resolve("wind-profile.csv"));
            assertTrue(windCsv.startsWith(WeatherAppFormatter.WIND_PROFILE_HEADER + "\n"));
            assertTrue(windCsv.split("\n").length >= 2);
            String tracksCsv = read(directory.resolve("tracks.csv"));
            assertTrue(tracksCsv.startsWith(WeatherAppFormatter.TRACKS_HEADER + "\n"));
            assertTrue(tracksCsv.contains("\nstorm,1,"));
            String sharedReport = read(directory.resolve("weather-report.txt"));
            assertTrue(sharedReport.startsWith("weather-report\n"));
            assertTrue(
                sharedReport
                    .contains("Shared WeatherReport view generated from the same headless WeatherApp runtime state."));
            assertTrue(sharedReport.contains("storms (1):"));
        } finally {
            deleteRecursive(directory);
        }
    }

    @Test
    public void pausedRunReportsUnavailableTimelineAndHonestOutlook() {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=smoke", "--duration=30", "--pause-at=0", "--resume-at=30",
                    "--slot-seconds=30" }));
        assertEquals("SINGLE_CELL", report.current().dominantStormName);
        assertFalse(
            report.storms()
                .isEmpty());
        for (WeatherAppReport.StormRow row : report.storms()) {
            assertFalse(row.simulated);
        }
        assertEquals(
            1,
            report.timeline()
                .size());
        WeatherAppReport.TimelineSlot slot = report.timeline()
            .get(0);
        assertFalse(slot.observerPresent);
        assertEquals(0, slot.sampleCount);
        assertEquals(-1, slot.activeStormCount);
        assertTrue(Double.isNaN(slot.minTemperatureCelsius));
        assertTrue(Double.isNaN(slot.maxStormIntensity));
        assertTrue(
            report.outlook()
                .size()
                == report.storms()
                    .size());
        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            assertEquals("OUTLOOK", row.basis);
            assertFalse(row.simulated);
            assertTrue(Double.isNaN(row.etaSeconds));
        }

        String json = FORMATTER.toJson(report);
        int outlookStart = json.indexOf("\"outlook\": [");
        int notesStart = json.indexOf("\"notes\": [");
        assertTrue(outlookStart > 0 && notesStart > outlookStart);
        String outlookJson = json.substring(outlookStart, notesStart);
        assertFalse(outlookJson.contains("NOWCAST"));
        assertTrue(outlookJson.contains("\"etaSeconds\": null"));
        assertFalse(outlookJson.contains("tornado"));
        assertFalse(outlookJson.contains("tornado genesis"));
        assertFalse(outlookJson.contains("path"));
        assertTrue(json.contains("never forecast future tornado genesis, tornado paths or tornado ETA"));
        assertTrue(json.contains("No ETA is reported for paused, offscreen or otherwise unavailable storm data."));
        assertTrue(
            FORMATTER.toTimelineCsv(report)
                .contains(",false,0,n/a,n/a,n/a,n/a,n/a,n/a,"));
    }

    @Test
    public void partialPauseMarksPausedSlotUnavailableAndKeepsPresentSlot() {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=smoke", "--duration=60", "--pause-at=30", "--resume-at=60",
                    "--slot-seconds=30" }));
        assertEquals(
            2,
            report.timeline()
                .size());
        WeatherAppReport.TimelineSlot present = report.timeline()
            .get(0);
        assertTrue(present.observerPresent);
        assertEquals(30, present.sampleCount);
        assertFalse(Double.isNaN(present.minTemperatureCelsius));

        WeatherAppReport.TimelineSlot paused = report.timeline()
            .get(1);
        assertFalse(paused.observerPresent);
        assertEquals(0, paused.sampleCount);
        assertTrue(Double.isNaN(paused.maxJetSpeedMps));
        assertEquals(-1, paused.activeStormCount);
    }

    @Test
    public void appIntegrationMatchesDirectAtmosphericRuntime() {
        WeatherAppOptions options = WeatherAppOptions
            .parse(new String[] { "--preset=smoke", "--seed=99", "--duration=20", "--timeline=none" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        WeatherAppReport report = WeatherApp.buildReport(options);

        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(options.seed(), effective.climateSource(), effective.climateConfig(), effective.simulationConfig())
            .mode(effective.climateMode())
            .jetStream(effective.jetConfig())
            .moistureGrid(
                -2048.0D,
                -2048.0D,
                32,
                32,
                128.0D,
                effective.initialMoisture(),
                effective.moistureFrontGain())
            .maxStepSeconds(1.0D)
            .build();
        options.presetDefinition()
            .seedSynopticFields(runtime, options.x(), options.z());
        for (WeatherAppPreset.StormPlan plan : options.presetDefinition()
            .stormPlans()) {
            runtime.spawnMatureStorm(plan.mode, options.x() + plan.offsetX, options.z() + plan.offsetZ);
        }
        List<WeatherObserver> observers = Collections.singletonList(new WeatherObserver(options.x(), options.z()));
        for (int i = 0; i < 20; i++) runtime.advance(1.0D, observers);

        assertEquals(runtime.timeSeconds(), report.current().timeSeconds, 1.0E-12D);
        assertEquals(
            runtime.sample(options.x(), options.z()).temperatureCelsius,
            report.current().temperatureCelsius,
            1.0E-12D);
        Storm storm = runtime.simulation()
            .field()
            .storms()
            .get(0);
        WeatherAppReport.StormRow row = report.storms()
            .get(0);
        assertEquals(storm.x(), row.x, 1.0E-12D);
        assertEquals(storm.z(), row.z, 1.0E-12D);
        assertEquals(storm.intensity(), row.intensity, 1.0E-12D);
        assertEquals(
            runtime.simulation()
                .timeSeconds(),
            report.current().timeSeconds,
            1.0E-12D);
    }

    @Test
    public void cliRunReturnsZeroAndInvalidArgsReturnTwo() throws Exception {
        Path directory = Files.createTempDirectory("fuzzi-weather-app-cli");
        try {
            ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
            ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
            PrintStream out = new PrintStream(outBytes, true, "UTF-8");
            PrintStream err = new PrintStream(errBytes, true, "UTF-8");

            int code = WeatherAppRunner.run(
                new String[] { "--preset=smoke", "--duration=10", "--format=csv", "--output=" + directory },
                out,
                err);
            assertEquals(0, code);
            String stdout = new String(outBytes.toByteArray(), StandardCharsets.UTF_8);
            assertTrue(stdout.contains(WeatherApp.OK_MARKER + " " + directory));
            assertTrue(Files.exists(directory.resolve("effective-config.csv")));
            assertFalse(Files.exists(directory.resolve("report.json")));

            outBytes.reset();
            errBytes.reset();
            code = WeatherAppRunner.run(new String[] { "--preset=nope" }, out, err);
            assertEquals(2, code);
            assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("Unknown preset"));

            outBytes.reset();
            errBytes.reset();
            code = WeatherAppRunner.run(new String[] { "--set", "jet.peakSpeedMps=500" }, out, err);
            assertEquals(2, code);
            assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("jet.peakSpeedMps"));

            outBytes.reset();
            errBytes.reset();
            code = WeatherAppRunner.run(new String[] { "--list-presets" }, out, err);
            assertEquals(0, code);
            String listText = new String(outBytes.toByteArray(), StandardCharsets.UTF_8);
            assertTrue(listText.contains(WeatherApp.LIST_PRESETS_MARKER));
            assertTrue(listText.contains("tornado"));

            outBytes.reset();
            errBytes.reset();
            code = WeatherAppRunner.run(new String[] { "--help" }, out, err);
            assertEquals(0, code);
            assertTrue(new String(outBytes.toByteArray(), StandardCharsets.UTF_8).contains("Usage:"));
        } finally {
            deleteRecursive(directory);
        }
    }

    @Test(timeout = 120000L)
    public void seasonalMultiHourRunShowsJetProgressionAcrossTimeline() {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=seasonal", "--duration=7200", "--timeline=hourly", "--slot-seconds=1200" }));
        assertEquals(7200.0D, report.current().timeSeconds, 1.0E-9D);
        assertEquals(
            6,
            report.timeline()
                .size());
        WeatherAppReport.TimelineSlot first = report.timeline()
            .get(0);
        WeatherAppReport.TimelineSlot last = report.timeline()
            .get(5);
        assertTrue(first.observerPresent);
        assertTrue(last.observerPresent);
        assertTrue(first.sampleCount > 0 && last.sampleCount > 0);
        assertNotEquals(first.maxJetSpeedMps, last.maxJetSpeedMps, 1.0E-3D);
        assertNotEquals(first.minTemperatureCelsius, last.minTemperatureCelsius, 1.0E-3D);
        assertNotNull(report.weatherReport());
        assertTrue(
            FORMATTER.toSharedWeatherReportText(report)
                .contains("weather-report"));
        assertFalse(
            FORMATTER.toJson(report)
                .contains("NaN"));
    }

    @Test(timeout = 60000L)
    public void tornadoPresetProducesNaturalObservedTornadoTrack() {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=tornado", "--duration=300", "--timeline=none" }));
        assertFalse(
            "expected natural tornado genesis for preset tuning",
            report.tornadoes()
                .isEmpty());
        WeatherAppReport.TornadoRow tornado = report.tornadoes()
            .get(0);
        assertTrue(tornado.simulated);
        assertTrue(tornado.parentStormId > 0L);
        String json = FORMATTER.toJson(report);
        assertTrue(json.contains("\"tornadoes\": ["));
        assertFalse(json.contains("tornado forecast"));
        // Outlook remains storm-only and never contains future tornado fields.
        int outlookStart = json.indexOf("\"outlook\": [");
        int notesStart = json.indexOf("\"notes\": [");
        String outlookJson = json.substring(outlookStart, notesStart);
        assertFalse(outlookJson.contains("tornado"));
    }

    private static WeatherAppEffectiveConfig.Row row(WeatherAppEffectiveConfig config, String key) {
        for (WeatherAppEffectiveConfig.Row row : config.rows()) {
            if (key.equals(row.key())) return row;
        }
        throw new AssertionError("missing row " + key);
    }

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static void deleteRecursive(Path path) throws IOException {
        if (path == null || !Files.exists(path)) return;
        Files.walk(path)
            .sorted(Collections.reverseOrder())
            .forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // best-effort cleanup
                }
            });
    }
}
