package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.Test;

public class WeatherAppLightningTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    private static WeatherAppReport run(String... args) {
        return WeatherApp.buildReport(WeatherAppOptions.parse(args));
    }

    private static WeatherAppEffectiveConfig.Row row(WeatherAppReport report, String key) {
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            if (key.equals(row.key())) return row;
        }
        throw new AssertionError("missing effective config row " + key);
    }

    private static void deleteRecursive(Path directory) throws Exception {
        if (directory == null || !Files.exists(directory)) return;
        try (java.util.stream.Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(java.util.Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception ignored) {
                        // best effort
                    }
                });
        }
    }

    @Test
    public void lightningPresetDemonstratesElectrificationAndTypedStrikes() {
        WeatherAppReport report = run("--preset=lightning", "--duration=120", "--timeline=none");
        WeatherAppReport.LightningSummary summary = report.lightning();
        assertEquals("true", row(report, "lightning.enabled").effectiveValue());
        assertEquals("0.55", row(report, "lightning.icChance").effectiveValue());
        assertEquals("preset", row(report, "lightning.icChance").source());
        assertEquals("1", row(report, "lightning.minFlashIntervalSeconds").effectiveValue());
        assertEquals("preset", row(report, "lightning.minFlashIntervalSeconds").source());
        assertTrue("expected at least one lightning strike", summary.totalStrikes > 0L);
        assertEquals(
            summary.totalStrikes,
            summary.intraCloudStrikes + summary.cloudToCloudStrikes + summary.cloudToGroundStrikes);
        assertTrue("expected intra-cloud strikes", summary.intraCloudStrikes > 0L);
        assertTrue("expected cloud-to-cloud strikes", summary.cloudToCloudStrikes > 0L);
        assertTrue("expected cloud-to-ground strikes", summary.cloudToGroundStrikes > 0L);
        assertTrue(summary.maxCharge01 > 0.0D);
        assertTrue(summary.maxChargeSeparation01 > 0.0D);
        assertTrue(summary.maxFlashRatePerSecond > 0.0D);

        String text = FORMATTER.toText(report);
        String json = FORMATTER.toJson(report);
        assertTrue(text.contains("schemaVersion: m6.3d-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3d-weather-app-1\""));
        assertTrue(text.contains("lightning (total="));
        assertTrue(text.contains("ic="));
        assertTrue(text.contains("cc="));
        assertTrue(text.contains("cg="));
        assertTrue(text.contains("electrifiedStorms="));
        assertTrue(json.contains("\"lightning\": {"));
        assertTrue(json.contains("\"intraCloudStrikes\""));
        assertTrue(json.contains("\"cloudToCloudStrikes\""));
        assertTrue(json.contains("\"cloudToGroundStrikes\""));
        assertFalse(text.contains("NaN"));
        assertFalse(text.contains("Infinity"));
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));
        assertEquals(120.0D, report.current().timeSeconds, 1.0E-9D);
        assertTrue(
            report.notes()
                .stream()
                .anyMatch(note -> note.contains("Lightning:")));
    }

    @Test
    public void lightningPresetWritesFifteenDeterministicFilesAndHonorsOverrides() throws Exception {
        WeatherAppReport first = run("--preset=lightning", "--duration=60", "--timeline=none");
        WeatherAppReport second = run("--preset=lightning", "--duration=60", "--timeline=none");
        assertEquals(FORMATTER.toText(first), FORMATTER.toText(second));
        assertEquals(FORMATTER.toJson(first), FORMATTER.toJson(second));
        assertTrue(first.lightning().totalStrikes > 0L);
        Path directory = Files.createTempDirectory("fuzzi-weather-app-lightning");
        try {
            List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(15, written.size());
            for (String name : new String[] { "report.txt", "weather-report.txt", "report.json", "effective-config.csv",
                "timeline.csv", "wind-profile.csv", "tracks.csv", "atmosphere.csv", "grid-profile.csv",
                "storm-feedback.csv", "surface.csv", "microphysics.csv", "hazards.csv", "warnings.csv",
                "verification.csv" }) {
                assertTrue("missing " + name, Files.exists(directory.resolve(name)));
            }
            assertTrue(
                Files.readAllLines(directory.resolve("report.txt"))
                    .stream()
                    .anyMatch(line -> line.startsWith("lightning (total=")));
        } finally {
            deleteRecursive(directory);
        }

        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset=lightning", "--duration=20", "--timeline=none", "--set", "lightning.enabled=false",
                "--set", "lightning.maxBranches=3", "--set", "lightning.leaderSegments=10" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertFalse(effective.lightningConfig().enabled);
        assertEquals(3, effective.lightningConfig().maxBranches);
        assertEquals(10, effective.lightningConfig().leaderSegments);
        WeatherAppReport disabled = WeatherApp.buildReport(options);
        assertEquals(0L, disabled.lightning().totalStrikes);
        assertEquals(0, disabled.lightning().electrifiedStorms);
        assertEquals("false", row(disabled, "lightning.enabled").effectiveValue());
        assertEquals("override", row(disabled, "lightning.enabled").source());
        assertEquals("3", row(disabled, "lightning.maxBranches").effectiveValue());
        assertEquals("10", row(disabled, "lightning.leaderSegments").effectiveValue());
        assertTrue(
            FORMATTER.toText(disabled)
                .contains("lightning (total=0"));
    }

    @Test
    public void pausedLightningPresetDoesNotInventStrikesOrElectrifiedStorms() {
        WeatherAppReport paused = run(
            "--preset=lightning",
            "--duration=30",
            "--pause-at=0",
            "--resume-at=30",
            "--timeline=none");
        assertEquals(0L, paused.lightning().totalStrikes);
        assertEquals(0, paused.lightning().intraCloudStrikes);
        assertEquals(0, paused.lightning().cloudToCloudStrikes);
        assertEquals(0, paused.lightning().cloudToGroundStrikes);
        assertEquals(0, paused.lightning().electrifiedStorms);
        assertEquals(0.0D, paused.lightning().maxCharge01, 0.0D);
        String text = FORMATTER.toText(paused);
        assertTrue(text.contains("lightning (total=0"));
        assertFalse(text.contains("NaN"));
        assertFalse(
            FORMATTER.toJson(paused)
                .contains("NaN"));
    }
}
