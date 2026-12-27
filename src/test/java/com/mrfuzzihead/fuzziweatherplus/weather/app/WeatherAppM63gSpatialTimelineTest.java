package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/** M6.3g opt-in per-slot spatial field snapshot observability (5x5 grid, end-of-slot rows). */
public class WeatherAppM63gSpatialTimelineTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    private static WeatherAppOptions spatialOptions(long duration, long slotSeconds) {
        return WeatherAppOptions.parse(
            new String[] { "--preset=grid", "--duration=" + duration, "--slot-seconds=" + slotSeconds,
                "--spatial-snapshots", "--format=all", "--set", "surface.enabled=true", "--set", "terrain.enabled=true",
                "--set", "microphysics.enabled=true", "--set", "grid.enabled=true" });
    }

    @Test
    public void spatialSnapshotsAreDeterministicFiniteBoundedAndPerSlot() throws Exception {
        WeatherAppReport first = WeatherApp.buildReport(spatialOptions(60L, 20L));
        WeatherAppReport second = WeatherApp.buildReport(spatialOptions(60L, 20L));
        assertEquals(
            3 * 25,
            first.spatialTimeline()
                .size());
        assertEquals(
            3 * 25,
            second.spatialTimeline()
                .size());

        Set<String> cellKeys = new HashSet<String>();
        int slotsWithVariation = 0;
        for (int slot = 0; slot < 3; slot++) {
            double minTemp = Double.POSITIVE_INFINITY;
            double maxTemp = Double.NEGATIVE_INFINITY;
            Set<String> cells = new HashSet<String>();
            for (int i = slot * 25; i < (slot + 1) * 25; i++) {
                WeatherAppReport.SpatialTimelineRow row = first.spatialTimeline()
                    .get(i);
                WeatherAppReport.SpatialTimelineRow repeat = second.spatialTimeline()
                    .get(i);
                assertEquals(slot, row.slotIndex);
                assertEquals(slot * 20.0D, row.startSeconds, 0.0D);
                assertEquals(Math.min(60.0D, (slot + 1) * 20.0D), row.endSeconds, 0.0D);
                assertTrue(cells.add(row.sampleX + "," + row.sampleZ));
                cellKeys.add(row.sampleX + "," + row.sampleZ);
                assertTrue(row.surfaceEnabled && row.terrainEnabled && row.microphysicsEnabled);
                assertFiniteAndBounded(row);
                assertEquals(row.x, repeat.x, 0.0D);
                assertEquals(row.temperatureC, repeat.temperatureC, 0.0D);
                assertEquals(row.pressureHpa, repeat.pressureHpa, 0.0D);
                assertEquals(row.cloud01, repeat.cloud01, 0.0D);
                assertEquals(row.surfaceMoisture01, repeat.surfaceMoisture01, 0.0D);
                assertEquals(row.reflectivityDbz, repeat.reflectivityDbz, 0.0D);
                minTemp = Math.min(minTemp, row.temperatureC);
                maxTemp = Math.max(maxTemp, row.temperatureC);
            }
            assertEquals(25, cells.size());
            if (maxTemp - minTemp > 1.0E-9D) slotsWithVariation++;
        }
        assertEquals(25, cellKeys.size());
        assertTrue("expected evolving 2D temperature fields across spatial samples", slotsWithVariation > 0);

        String csv = FORMATTER.toSpatialTimelineCsv(first);
        assertTrue(csv.startsWith(WeatherAppFormatter.SPATIAL_TIMELINE_HEADER));
        assertEquals(1 + 75, csv.split("\n").length);
        assertEquals(csv, FORMATTER.toSpatialTimelineCsv(second));
        String json = FORMATTER.toJson(first);
        assertTrue(json.contains("\"spatialTimeline\""));
        assertEquals(json, FORMATTER.toJson(second));
        String text = FORMATTER.toText(first);
        assertTrue(text.contains("schemaVersion: m6.3g-weather-app-1"));
        assertTrue(text.contains("M6.3g per-slot spatial field snapshots (slots=3, rows=75"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3g-weather-app-1\""));

        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63g-spatial");
        List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        Path spatialFile = directory.resolve("spatial_timeline.csv");
        assertTrue(Files.exists(spatialFile));
        assertTrue(written.contains(spatialFile));
        String fileText = new String(Files.readAllBytes(spatialFile), StandardCharsets.UTF_8);
        assertEquals(csv, fileText);

        WeatherAppReport partial = WeatherApp.buildReport(spatialOptions(50L, 20L));
        assertEquals(
            3 * 25,
            partial.spatialTimeline()
                .size());
        WeatherAppReport.SpatialTimelineRow last = partial.spatialTimeline()
            .get(
                partial.spatialTimeline()
                    .size() - 1);
        assertEquals(2, last.slotIndex);
        assertEquals(40.0D, last.startSeconds, 0.0D);
        assertEquals(50.0D, last.endSeconds, 0.0D);
    }

    @Test
    public void spatialSnapshotsOptionValidationAndLegacyDefaultOutputPreserved() throws Exception {
        WeatherAppOptions enabled = WeatherAppOptions.parse(new String[] { "--preset=grid", "--spatial-snapshots" });
        assertTrue(enabled.spatialSnapshots());
        WeatherAppOptions disabled = WeatherAppOptions.parse(new String[] { "--preset=grid" });
        assertFalse(disabled.spatialSnapshots());

        expectIllegal(new String[] { "--preset=smoke", "--spatial-snapshots" }, "grid.enabled=true");
        expectIllegal(new String[] { "--preset=grid", "--timeline=none", "--spatial-snapshots" }, "timeline");

        WeatherAppReport legacy = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=grid", "--duration=20", "--format=all" }));
        assertTrue(
            legacy.spatialTimeline()
                .isEmpty());
        assertEquals("", FORMATTER.toSpatialTimelineCsv(legacy));
        assertFalse(
            FORMATTER.toJson(legacy)
                .contains("\"spatialTimeline\""));
        assertFalse(
            FORMATTER.toText(legacy)
                .contains("M6.3g per-slot spatial"));
        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63g-legacy");
        FORMATTER.writeFiles(legacy, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        assertFalse(Files.exists(directory.resolve("spatial_timeline.csv")));
    }

    @Test
    public void pausedSlotStillRecordsSpatialSnapshotRows() {
        WeatherAppReport paused = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=grid", "--duration=60", "--slot-seconds=60", "--pause-at=30", "--resume-at=60",
                    "--spatial-snapshots", "--format=all" }));
        assertEquals(
            25,
            paused.spatialTimeline()
                .size());
        WeatherAppReport.SpatialTimelineRow row = paused.spatialTimeline()
            .get(0);
        assertEquals(0, row.slotIndex);
        assertEquals(0.0D, row.startSeconds, 0.0D);
        assertEquals(60.0D, row.endSeconds, 0.0D);
        assertTrue(Double.isFinite(row.temperatureC));
        assertTrue(Double.isFinite(row.pressureHpa));
    }

    @Test
    public void spatialSnapshotsMarkUnavailableOptionalFieldsAsNotAvailable() throws Exception {
        WeatherAppReport gridOnly = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=grid", "--duration=20", "--slot-seconds=20", "--spatial-snapshots",
                    "--format=all" }));
        assertEquals(
            25,
            gridOnly.spatialTimeline()
                .size());
        for (WeatherAppReport.SpatialTimelineRow row : gridOnly.spatialTimeline()) {
            assertFalse(row.surfaceEnabled);
            assertFalse(row.microphysicsEnabled);
            assertTrue(Double.isNaN(row.surfaceMoisture01));
            assertTrue(Double.isNaN(row.rootZoneMoisture01));
            assertTrue(Double.isNaN(row.snowDepthMeters));
            assertTrue(Double.isNaN(row.surfaceRainRate01));
            assertTrue(Double.isNaN(row.reflectivityDbz));
            assertTrue(Double.isFinite(row.temperatureC));
            assertTrue(Double.isFinite(row.pressureHpa));
        }
        String csv = FORMATTER.toSpatialTimelineCsv(gridOnly);
        assertTrue(csv.contains("n/a"));
        assertTrue(csv.contains(",false,false,false"));
        String json = FORMATTER.toJson(gridOnly);
        assertTrue(json.contains("\"surfaceEnabled\": false"));
        assertTrue(json.contains("\"microphysicsEnabled\": false"));
        assertTrue(
            FORMATTER.toText(gridOnly)
                .contains("maxRain=n/a"));
    }

    private static void expectIllegal(String[] args, String messagePart) {
        try {
            WeatherAppOptions.parse(args);
            fail("expected IllegalArgumentException for " + java.util.Arrays.toString(args));
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage(),
                expected.getMessage()
                    .contains(messagePart));
        }
    }

    private static void assertFiniteAndBounded(WeatherAppReport.SpatialTimelineRow row) {
        for (double value : new double[] { row.x, row.z, row.temperatureC, row.pressureHpa, row.humidity, row.cloud01,
            row.windXMps, row.windZMps, row.capeJPerKg, row.surfaceMoisture01, row.rootZoneMoisture01,
            row.snowDepthMeters, row.surfaceRainRate01, row.reflectivityDbz }) {
            assertTrue("non-finite spatial value " + value, Double.isFinite(value));
        }
        assertTrue(row.temperatureC > -150.0D && row.temperatureC < 120.0D);
        assertTrue(row.pressureHpa > 200.0D && row.pressureHpa < 1400.0D);
        assertTrue(row.humidity >= 0.0D && row.humidity <= 2.0D);
        assertTrue(row.cloud01 >= 0.0D && row.cloud01 <= 1.0D + 1.0E-9D);
        assertTrue(row.surfaceMoisture01 >= 0.0D && row.surfaceMoisture01 <= 2.0D);
        assertTrue(row.rootZoneMoisture01 >= 0.0D && row.rootZoneMoisture01 <= 2.0D);
        assertTrue(row.snowDepthMeters >= 0.0D);
        assertTrue(row.surfaceRainRate01 >= 0.0D);
        assertTrue(row.reflectivityDbz > -100.0D && row.reflectivityDbz < 100.0D);
    }
}
