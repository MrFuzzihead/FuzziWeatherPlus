package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.Test;

public class WeatherAppGridTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void gridPresetIsActiveStableAndWritesTenFiles() throws Exception {
        String[] args = { "--preset=grid", "--format=all" };
        WeatherAppReport first = WeatherApp.buildReport(WeatherAppOptions.parse(args));
        WeatherAppReport second = WeatherApp.buildReport(WeatherAppOptions.parse(args));

        assertTrue("grid preset should enable grid", first.grid().enabled);
        assertTrue("grid preset should initialize grid", first.grid().active);
        assertTrue("grid should advance", first.grid().updateCount > 0L);
        assertEquals(16, first.grid().widthCells);
        assertEquals(16, first.grid().heightCells);
        assertEquals(8, first.grid().levelCount);
        assertEquals(
            8,
            first.gridProfile()
                .size());
        for (WeatherAppReport.GridLevelRow row : first.gridProfile()) {
            assertFinite(row.heightMeters, "height");
            assertFinite(row.temperatureC, "temperature");
            assertFinite(row.dewPointC, "dewPoint");
            assertFinite(row.pressureHpa, "pressure");
            assertFinite(row.humidity, "humidity");
            assertFinite(row.windXMps, "windX");
            assertFinite(row.windZMps, "windZ");
            assertFinite(row.cloud01, "cloud");
            assertFinite(row.columnFrontogenesis01, "frontogenesis");
            assertFinite(row.columnJetLift01, "jetLift");
            assertFinite(row.columnFrontLift01, "frontLift");
            assertFinite(row.coldPoolDepthMeters, "coldPool");
        }
        assertTrue(
            "grid preset should auto initiate at least one storm beyond the preset plan: storms=" + first.storms()
                .size()
                + " events="
                + first.events()
                    .size(),
            !first.storms()
                .isEmpty()
                && first.storms()
                    .size() >= 2);
        assertTrue(
            FORMATTER.toText(first)
                .contains("Atmosphere grid enabled"));
        assertTrue(
            FORMATTER.toText(first)
                .contains("schemaVersion: " + "m6.2c-weather-app-1"));
        assertTrue(
            FORMATTER.toJson(first)
                .contains("\"schemaVersion\": \"" + "m6.2c-weather-app-1\""));

        assertEquals(FORMATTER.toText(first), FORMATTER.toText(second));
        assertEquals(FORMATTER.toJson(first), FORMATTER.toJson(second));
        assertEquals(FORMATTER.toEffectiveConfigCsv(first), FORMATTER.toEffectiveConfigCsv(second));
        assertEquals(FORMATTER.toTimelineCsv(first), FORMATTER.toTimelineCsv(second));
        assertEquals(FORMATTER.toWindProfileCsv(first), FORMATTER.toWindProfileCsv(second));
        assertEquals(FORMATTER.toTracksCsv(first), FORMATTER.toTracksCsv(second));
        assertEquals(FORMATTER.toAtmosphereCsv(first), FORMATTER.toAtmosphereCsv(second));
        assertEquals(FORMATTER.toGridProfileCsv(first), FORMATTER.toGridProfileCsv(second));
        assertEquals(FORMATTER.toStormFeedbackCsv(first), FORMATTER.toStormFeedbackCsv(second));

        Path directory = Files.createTempDirectory("fuzzi-weather-app-grid");
        try {
            List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(10, written.size());
            for (String name : new String[] { "report.txt", "weather-report.txt", "report.json", "effective-config.csv",
                "timeline.csv", "wind-profile.csv", "tracks.csv", "atmosphere.csv", "grid-profile.csv",
                "storm-feedback.csv" }) {
                assertTrue("missing " + name, Files.exists(directory.resolve(name)));
            }
            String atmosphere = read(directory.resolve("atmosphere.csv"));
            assertTrue(atmosphere.startsWith(WeatherAppFormatter.ATMOSPHERE_HEADER + "\n"));
            assertTrue(atmosphere.split("\n").length >= 2);
            String gridProfile = read(directory.resolve("grid-profile.csv"));
            assertTrue(gridProfile.startsWith(WeatherAppFormatter.GRID_PROFILE_HEADER + "\n"));
            assertEquals(9, gridProfile.split("\n").length);
            String feedback = read(directory.resolve("storm-feedback.csv"));
            assertTrue(feedback.startsWith(WeatherAppFormatter.STORM_FEEDBACK_HEADER + "\n"));
            String timeline = read(directory.resolve("timeline.csv"));
            assertTrue(timeline.startsWith(WeatherAppFormatter.TIMELINE_HEADER + "\n"));
            assertFalse(atmosphere.contains("NaN"));
            assertFalse(gridProfile.contains("NaN"));
            assertFalse(feedback.contains("NaN"));
        } finally {
            deleteRecursive(directory);
        }
    }

    @Test
    public void frontPresetShowsFrontogenesisJetLiftAndLayeredWind() {
        WeatherAppReport report = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=front" }));
        assertTrue(report.grid().enabled);
        assertTrue(report.grid().active);
        assertTrue("maxFrontogenesis01=" + report.grid().maxFrontogenesis01, report.grid().maxFrontogenesis01 > 0.0D);
        assertTrue("maxJetLift01=" + report.grid().maxJetLift01, report.grid().maxJetLift01 > 0.0D);
        assertEquals(
            8,
            report.gridProfile()
                .size());
        WeatherAppReport.GridLevelRow surface = report.gridProfile()
            .get(0);
        WeatherAppReport.GridLevelRow upper = report.gridProfile()
            .get(7);
        double surfaceSpeed = Math.hypot(surface.windXMps, surface.windZMps);
        double upperSpeed = Math.hypot(upper.windXMps, upper.windZMps);
        assertTrue(
            "upper wind should differ from surface: surface=" + surfaceSpeed + " upper=" + upperSpeed,
            Math.abs(surface.windXMps - upper.windXMps) + Math.abs(surface.windZMps - upper.windZMps) > 1.0E-3D);
        for (WeatherAppReport.GridLevelRow row : report.gridProfile()) {
            assertFinite(row.heightMeters, "height");
            assertFinite(row.temperatureC, "temperature");
            assertFinite(row.windXMps, "windX");
            assertFinite(row.windZMps, "windZ");
            assertFinite(row.humidity, "humidity");
            assertFinite(row.cloud01, "cloud");
        }
        assertFalse(
            FORMATTER.toJson(report)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(report)
                .contains("Infinity"));
    }

    @Test
    public void feedbackPresetShowsStormFeedbackAndDiffersWhenFeedbackDisabled() {
        WeatherAppReport feedback = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=feedback" }));
        WeatherAppReport zero = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=feedback", "--set", "grid.stormCoolingCPerSec=0", "--set",
                    "grid.stormDowndraftMps=0", "--set", "grid.stormEvapFraction=0" }));

        assertTrue(feedback.grid().enabled);
        assertTrue(feedback.grid().active);
        assertTrue("feedbackStormCount=" + feedback.grid().feedbackStormCount, feedback.grid().feedbackStormCount > 0);
        assertTrue("feedbackCoolingC=" + feedback.grid().feedbackCoolingC, feedback.grid().feedbackCoolingC > 0.0D);
        assertTrue(
            "feedbackColdPoolAddedMeters=" + feedback.grid().feedbackColdPoolAddedMeters,
            feedback.grid().feedbackColdPoolAddedMeters > 0.0D);
        assertTrue("maxCloud01=" + feedback.grid().maxCloud01, feedback.grid().maxCloud01 > 0.0D);
        assertFalse(
            feedback.stormFeedback()
                .isEmpty());
        assertTrue(
            feedback.stormFeedback()
                .size() == 1);
        WeatherAppReport.StormFeedbackRow row = feedback.stormFeedback()
            .get(0);
        assertTrue(row.stormId > 0L);
        assertFinite(row.x, "storm x");
        assertFinite(row.z, "storm z");
        assertFinite(row.radiusMeters, "radius");
        assertFinite(row.precipitation01, "precipitation");
        assertFinite(row.downdraft01, "downdraft");
        assertFinite(row.coldPoolStrength01, "coldPoolStrength");

        assertTrue(
            "feedback run should be cooler than zero-feedback run: mean=" + feedback.grid().meanTemperatureC
                + " zero="
                + zero.grid().meanTemperatureC,
            feedback.grid().meanTemperatureC < zero.grid().meanTemperatureC);
        assertTrue(
            "feedback run should be cooler at the observer: current=" + feedback.current().temperatureCelsius
                + " zero="
                + zero.current().temperatureCelsius,
            feedback.current().temperatureCelsius < zero.current().temperatureCelsius);
        assertTrue(
            "feedback cooling should be disabled in zero-feedback run: feedback=" + feedback.grid().feedbackCoolingC
                + " zero="
                + zero.grid().feedbackCoolingC,
            feedback.grid().feedbackCoolingC > 0.0D && zero.grid().feedbackCoolingC == 0.0D);
        assertTrue(
            "feedback run should record cold-pool growth: feedback=" + feedback.grid().feedbackColdPoolAddedMeters
                + " zero="
                + zero.grid().feedbackColdPoolAddedMeters,
            feedback.grid().feedbackColdPoolAddedMeters > 0.0D && zero.grid().feedbackColdPoolAddedMeters > 0.0D);
        assertTrue(
            "feedback evap return should be positive and disabled in zero run: feedback="
                + feedback.grid().feedbackEvapReturn
                + " zero="
                + zero.grid().feedbackEvapReturn,
            feedback.grid().feedbackEvapReturn > 0.0D && zero.grid().feedbackEvapReturn == 0.0D);
        assertFalse(
            FORMATTER.toJson(feedback)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(feedback)
                .contains("Infinity"));
    }

    @Test
    public void cappedPresetSuppressesAutoInitiationAndOverridesAllowIt() {
        WeatherAppReport capped = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=capped" }));
        assertTrue(capped.grid().enabled);
        assertTrue(capped.grid().active);
        assertTrue("suppressedCellCount=" + capped.grid().suppressedCellCount, capped.grid().suppressedCellCount > 0);
        assertTrue(
            "capped preset should not spawn storms",
            capped.storms()
                .isEmpty());
        assertTrue(
            FORMATTER.toJson(capped)
                .contains("\"autoSpawn\": \"true\"")
                || FORMATTER.toEffectiveConfigCsv(capped)
                    .contains("storm.autoSpawn,true,"));
        assertFalse(
            FORMATTER.toJson(capped)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(capped)
                .contains("Infinity"));

        WeatherAppReport overridden = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=capped", "--set", "boundary.minInitiationFactor=0", "--set",
                    "weather.sourceNormalizedTemperature=0.85", "--set", "weather.sourceRelativeHumidity=0.85" }));
        assertTrue(overridden.grid().enabled);
        assertTrue(
            "override should allow auto initiation and yield a storm; events=" + overridden.events()
                .size() + " suppressed=" + overridden.grid().suppressedCellCount,
            !overridden.storms()
                .isEmpty());
        assertEquals("0", row(overridden.effectiveConfig(), "boundary.minInitiationFactor").effectiveValue());
        assertEquals("override", row(overridden.effectiveConfig(), "boundary.minInitiationFactor").source());
    }

    @Test
    public void gridAndBoundaryOverridesProvenanceAndValidation() throws Exception {
        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset=baseline", "--duration=15", "--set", "grid.enabled=true", "--set",
                "grid.widthCells=24", "--set", "boundary.minInitiationFactor=0.5" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertEquals("true", effective.effectiveValue("grid.enabled"));
        assertEquals(24, effective.gridConfig().widthCells);
        assertEquals(0.5D, effective.boundaryConfig().minInitiationFactor, 0.0D);
        WeatherAppEffectiveConfig.Row enabledRow = row(effective, "grid.enabled");
        assertEquals("true", enabledRow.effectiveValue());
        assertEquals("override", enabledRow.source());
        assertEquals("false", enabledRow.defaultValue());
        assertEquals("false", enabledRow.presetValue());

        WeatherAppEffectiveConfig gridPreset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.GRID,
            Collections.<String, String>emptyMap());
        WeatherAppEffectiveConfig.Row presetEnabled = row(gridPreset, "grid.enabled");
        assertEquals("true", presetEnabled.effectiveValue());
        assertEquals("preset", presetEnabled.source());
        assertEquals("false", presetEnabled.defaultValue());
        assertEquals("true", presetEnabled.presetValue());
        assertEquals("16", row(gridPreset, "grid.widthCells").effectiveValue());
        WeatherAppEffectiveConfig cappedPreset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.CAPPED,
            Collections.<String, String>emptyMap());
        assertEquals("0.8", row(cappedPreset, "boundary.minInitiationFactor").effectiveValue());

        WeatherAppReport report = WeatherApp.buildReport(options);
        assertTrue(report.grid().enabled);
        assertTrue(report.grid().active);
        assertEquals(24, report.grid().widthCells);
        assertEquals(0.5D, report.grid().minInitiationFactor, 0.0D);
        assertEquals(0.5D, report.boundary().boundaryMinInitiationFactor, 0.0D);
        assertTrue(
            report.gridProfile()
                .size() == 8);
        assertEquals("true", row(effective, "grid.enabled").effectiveValue());
        assertEquals("24", row(effective, "grid.widthCells").effectiveValue());
        assertEquals("true", row(report.effectiveConfig(), "grid.enabled").effectiveValue());
        assertEquals("24", row(report.effectiveConfig(), "grid.widthCells").effectiveValue());

        // Invalid keys and ranges fail parsing.
        expectIllegal(new String[] { "--set", "grid.unknown=1" });
        expectIllegal(new String[] { "--set", "boundary.unknown=1" });
        expectIllegal(new String[] { "--set", "grid.widthCells=100" });
        expectIllegal(new String[] { "--set", "grid.cellSizeMeters=10" });
        expectIllegal(new String[] { "--set", "grid.updateIntervalSeconds=0.5" });
        expectIllegal(new String[] { "--set", "grid.stormFeedbackRadiusFactor=3" });
        expectIllegal(new String[] { "--set", "boundary.pblMinMeters=40" });
        expectIllegal(new String[] { "--set", "boundary.cinScaleJPerKg=5" });
        expectIllegal(new String[] { "--set", "boundary.minInitiationFactor=1.5" });
        try {
            WeatherAppOptions.parse(
                new String[] { "--preset=grid", "--set", "boundary.pblMinMeters=500", "--set",
                    "boundary.pblMaxMeters=300" });
            fail("Expected IllegalArgumentException for pblMax < pblMin");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
            assertTrue(
                expected.getMessage(),
                expected.getMessage()
                    .toLowerCase(Locale.ROOT)
                    .contains("pbl"));
        }

        // CLI returns exit code 2 for invalid grid/boundary overrides.
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBytes, true, "UTF-8");
        PrintStream err = new PrintStream(errBytes, true, "UTF-8");
        int code = WeatherAppRunner.run(new String[] { "--set", "grid.widthCells=999" }, out, err);
        assertEquals(2, code);
        assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("grid.widthCells"));
        errBytes.reset();
        code = WeatherAppRunner.run(
            new String[] { "--preset=grid", "--set", "boundary.pblMinMeters=500", "--set",
                "boundary.pblMaxMeters=200" },
            out,
            err);
        assertEquals(2, code);
        assertTrue(
            new String(errBytes.toByteArray(), StandardCharsets.UTF_8).toLowerCase(Locale.ROOT)
                .contains("pbl"));
    }

    @Test
    public void disabledLegacyPresetStaysSevenFilesAndHonestDisabledSections() throws Exception {
        Path directory = Files.createTempDirectory("fuzzi-weather-app-grid-disabled");
        try {
            WeatherAppReport report = WeatherApp
                .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=20" }));
            assertFalse(report.grid().enabled);
            assertFalse(report.grid().active);
            assertTrue(Double.isNaN(report.grid().meanTemperatureC));
            assertTrue(Double.isNaN(report.grid().originX));
            assertTrue(
                report.gridProfile()
                    .isEmpty());
            assertTrue(
                report.stormFeedback()
                    .isEmpty());
            String text = FORMATTER.toText(report);
            assertTrue(text.contains("grid (disabled):"));
            assertTrue(text.contains("boundary (disabled):"));
            assertTrue(text.contains("gridProfile (0):"));
            assertTrue(text.contains("stormFeedback (0):"));
            assertTrue(text.contains("Atmosphere grid disabled: legacy analytic atmosphere path only"));
            assertFalse(text.contains("NaN"));
            assertFalse(text.contains("Infinity"));

            String json = FORMATTER.toJson(report);
            assertTrue(json.contains("\"grid\": {"));
            assertTrue(json.contains("\"boundary\": {"));
            assertTrue(json.contains("\"gridProfile\": ["));
            assertTrue(json.contains("\"stormFeedback\": ["));
            assertTrue(json.contains("\"enabled\": false"));
            assertTrue(json.contains("\"active\": false"));
            assertTrue(json.contains("\"originX\": null"));
            assertFalse(json.contains("NaN"));
            assertFalse(json.contains("Infinity"));

            List<Path> written = FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(7, written.size());
            assertFalse(Files.exists(directory.resolve("atmosphere.csv")));
            assertFalse(Files.exists(directory.resolve("grid-profile.csv")));
            assertFalse(Files.exists(directory.resolve("storm-feedback.csv")));
        } finally {
            deleteRecursive(directory);
        }
    }

    @Test
    public void pausedGridPresetReportsUnavailableTimelineAndHonestOutlook() {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=grid", "--duration=30", "--pause-at=0", "--resume-at=30",
                    "--slot-seconds=30" }));
        assertTrue(report.grid().enabled);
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
        assertFalse(slot.gridActive);
        assertTrue(Double.isNaN(slot.maxFrontogenesis01));
        assertTrue(Double.isNaN(slot.maxJetLift01));
        assertTrue(Double.isNaN(slot.minInitiationFactor01));
        assertTrue(Double.isNaN(slot.maxCinJPerKg));
        assertTrue(Double.isNaN(slot.maxColdPoolDepthMeters));
        assertTrue(Double.isNaN(slot.maxCloud01));

        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            assertEquals("OUTLOOK", row.basis);
            assertFalse(row.simulated);
            assertTrue(Double.isNaN(row.etaSeconds));
        }
        String json = FORMATTER.toJson(report);
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));
        int outlookStart = json.indexOf("\"outlook\": [");
        int notesStart = json.indexOf("\"notes\": [");
        assertTrue(outlookStart > 0 && notesStart > outlookStart);
        String outlookJson = json.substring(outlookStart, notesStart);
        assertFalse(outlookJson.contains("tornado"));
        assertTrue(outlookJson.contains("\"etaSeconds\": null"));
        assertTrue(json.contains("No ETA is reported for paused, offscreen or otherwise unavailable storm data."));
        String timelineCsv = FORMATTER.toTimelineCsv(report);
        assertTrue(timelineCsv.contains(",false,0,n/a,n/a,n/a,n/a,n/a,n/a,"));
        assertTrue(timelineCsv.contains(",false,n/a,n/a,n/a,n/a,n/a,n/a"));
    }

    @Test
    public void allAppSourcesAvoidMinecraftImports() throws IOException {
        Path dir = Paths.get("src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/app");
        assertTrue("expected app source dir " + dir, Files.isDirectory(dir));
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> javaFiles = new java.util.ArrayList<Path>();
            files.filter(
                p -> p.getFileName()
                    .toString()
                    .endsWith(".java"))
                .forEach(javaFiles::add);
            assertFalse(javaFiles.isEmpty());
            for (Path file : javaFiles) {
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                assertFalse(file.getFileName() + " imports net.minecraft", source.contains("net.minecraft"));
            }
        }
    }

    private static WeatherAppEffectiveConfig.Row row(WeatherAppEffectiveConfig config, String key) {
        return row(config.rows(), key);
    }

    private static WeatherAppEffectiveConfig.Row row(List<WeatherAppEffectiveConfig.Row> rows, String key) {
        for (WeatherAppEffectiveConfig.Row row : rows) {
            if (key.equals(row.key())) return row;
        }
        throw new AssertionError("missing row " + key);
    }

    private static void assertFinite(double value, String name) {
        assertTrue(name + " should be finite, got " + value, Double.isFinite(value));
    }

    private static void expectIllegal(String[] args) {
        try {
            WeatherAppOptions.parse(args);
            fail("Expected IllegalArgumentException for args");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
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
