package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;

public class WeatherAppHazardVerificationTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    private static WeatherAppReport run(String... args) {
        return WeatherApp.buildReport(WeatherAppOptions.parse(args));
    }

    private static String read(Path path) throws Exception {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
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
    public void hazardsPresetDemonstratesObservedHazardsWarningsAndVerification() {
        WeatherAppReport report = run("--preset=hazards", "--duration=300", "--format=all");
        assertEquals("true", row(report, "hazard.enabled").effectiveValue());
        assertEquals("true", row(report, "warning.enabled").effectiveValue());
        assertEquals("true", row(report, "verification.enabled").effectiveValue());
        assertEquals("preset", row(report, "hazard.enabled").source());
        assertTrue(
            "expected observed hazards, got " + report.hazards()
                .size(),
            !report.hazards()
                .isEmpty());
        Set<String> hazardTypes = new HashSet<String>();
        for (WeatherAppReport.HazardRow row : report.hazards()) hazardTypes.add(row.type);
        assertTrue(
            "expected downburst/hail/flood hazards in " + hazardTypes,
            hazardTypes.contains("DOWNBURST_WIND") || hazardTypes.contains("HAIL")
                || hazardTypes.contains("HEAVY_RAIN_FLASH_FLOOD"));
        assertTrue(
            "expected warnings, got " + report.warnings()
                .size(),
            !report.warnings()
                .isEmpty());
        Set<String> warningStates = new HashSet<String>();
        for (WeatherAppReport.WarningRow row : report.warnings()) warningStates.add(row.state);
        assertTrue(
            "expected update/expire lifecycle in " + warningStates,
            warningStates.contains("UPDATED") && warningStates.contains("EXPIRED"));
        boolean sawIssuedTransitions = false;
        for (WeatherAppReport.WarningRow row : report.warnings()) {
            if (row.transitions > 0 && row.issuedAtSeconds <= row.updatedAtSeconds) sawIssuedTransitions = true;
        }
        assertTrue("expected warnings issued before updates", sawIssuedTransitions);
        assertTrue(
            "expected uncertainty windows, got " + report.uncertainty()
                .size(),
            !report.uncertainty()
                .isEmpty());
        assertTrue(
            "expected verification forecasts, got " + report.verificationForecasts()
                .size(),
            !report.verificationForecasts()
                .isEmpty());
        assertTrue(
            "expected verification warning records, got " + report.verificationWarnings()
                .size(),
            !report.verificationWarnings()
                .isEmpty());
        boolean sawVerifiedPriorWarning = false;
        for (VerificationMonitor.WarningRecord record : report.verificationWarnings()) {
            if (VerificationMonitor.OUTCOME_VERIFIED.equals(record.outcome)) {
                sawVerifiedPriorWarning = true;
                assertTrue("warnings must verify against later observations", record.leadTimeSeconds >= 1.0D);
            }
        }
        assertTrue("expected verified prior warning", sawVerifiedPriorWarning);
        assertTrue("expected verification summary records", report.verification().forecastRecords > 0);
        for (WeatherAppReport.HazardRow row : report.hazards()) {
            assertTrue(Double.isFinite(row.centerX) && Double.isFinite(row.centerZ));
            assertTrue(row.radiusMeters > 0.0D);
            assertTrue(row.expiresAtSeconds > row.lastObservedAtSeconds);
        }
        for (WeatherAppReport.WarningRow row : report.warnings()) {
            assertTrue(row.confidence01 >= 0.0D && row.confidence01 <= 1.0D);
            assertTrue(row.polygonX.size() >= 4 && row.polygonX.size() == row.polygonZ.size());
            assertTrue(row.radiusMeters > 0.0D);
        }
        for (WeatherAppReport.UncertaintyRow row : report.uncertainty()) {
            assertTrue(row.minRangeBlocks <= row.nominalRangeBlocks + 1.0E-9D);
            assertTrue(row.nominalRangeBlocks <= row.maxRangeBlocks + 1.0E-9D);
            if (row.hasEtaWindow) {
                assertTrue(row.minEtaSeconds <= row.nominalEtaSeconds + 1.0E-9D);
                assertTrue(row.nominalEtaSeconds <= row.maxEtaSeconds + 1.0E-9D);
                assertTrue(row.simulated);
            }
        }
    }

    @Test
    public void hazardsPresetShortRunShowsIssuedWarningBeforeUpdateCooldown() {
        WeatherAppReport report = run("--preset=hazards", "--duration=3", "--timeline=none");
        boolean issued = false;
        for (WeatherAppReport.WarningRow row : report.warnings()) {
            if ("ISSUED".equals(row.state) && row.transitions == 0) issued = true;
        }
        assertTrue("expected an ISSUED warning before update cooldown", issued);
    }

    @Test
    public void verifyPresetProducesUncertaintyAndVerificationHindcastRows() {
        WeatherAppReport report = run("--preset=verify", "--duration=360", "--timeline=none");
        assertEquals("true", row(report, "verification.enabled").effectiveValue());
        assertFalse(
            "verify preset expects forecast verification records",
            report.verificationForecasts()
                .isEmpty());
        assertFalse(
            "verify preset expects uncertainty windows",
            report.uncertainty()
                .isEmpty());
        assertTrue(
            "verify preset expects observed hazards from simulated storm",
            !report.hazards()
                .isEmpty());
        for (WeatherAppReport.UncertaintyRow row : report.uncertainty()) {
            assertTrue(row.minRangeBlocks <= row.nominalRangeBlocks + 1.0E-9D);
            assertTrue(row.nominalRangeBlocks <= row.maxRangeBlocks + 1.0E-9D);
            assertFalse(
                row.summary.toLowerCase()
                    .contains("future tornado"));
        }
        for (VerificationMonitor.ForecastRecord record : report.verificationForecasts()) {
            assertTrue(Double.isFinite(record.issuedAtSeconds));
            if (record.basis.name()
                .equals("NOWCAST")) {
                assertTrue(record.etaSeconds >= 0.0D);
            }
        }
    }

    @Test
    public void pausedHazardsPresetDoesNotInventWarningsOrEta() {
        WeatherAppReport report = run(
            "--preset=hazards",
            "--duration=60",
            "--pause-at=0",
            "--resume-at=60",
            "--timeline=none");
        assertEquals(
            "0 observed hazards while paused",
            0,
            report.hazards()
                .size());
        assertEquals(
            "0 warnings while paused",
            0,
            report.warnings()
                .size());
        for (WeatherAppReport.UncertaintyRow row : report.uncertainty()) {
            assertFalse("paused storm must not invent ETA window", row.hasEtaWindow);
            assertEquals("n/a eta not invented", -1.0D, row.nominalEtaSeconds, 0.0D);
        }
        assertEquals(0, report.verification().forecastHits);
        assertEquals(0, report.verification().forecastFalseAlarms);
        assertEquals(0, report.verification().warningRecords);
        String text = FORMATTER.toText(report);
        String json = FORMATTER.toJson(report);
        assertFalse(text.contains("NaN"));
        assertFalse(text.contains("Infinity"));
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));
        assertTrue(text.contains("schemaVersion: m6.2f-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.2f-weather-app-1\""));
    }

    @Test
    public void newPresetsWriteFifteenDeterministicFilesWithBoundedCsv() throws Exception {
        for (String preset : new String[] { "hazards", "verify" }) {
            WeatherAppReport first = run("--preset=" + preset, "--format=all");
            WeatherAppReport second = run("--preset=" + preset, "--format=all");
            assertEquals(FORMATTER.toText(first), FORMATTER.toText(second));
            assertEquals(FORMATTER.toJson(first), FORMATTER.toJson(second));
            assertEquals(FORMATTER.toHazardsCsv(first), FORMATTER.toHazardsCsv(second));
            assertEquals(FORMATTER.toWarningsCsv(first), FORMATTER.toWarningsCsv(second));
            assertEquals(FORMATTER.toVerificationCsv(first), FORMATTER.toVerificationCsv(second));
            assertFalse(
                FORMATTER.toText(first)
                    .contains("NaN"));
            assertFalse(
                FORMATTER.toText(first)
                    .contains("Infinity"));
            assertFalse(
                FORMATTER.toJson(first)
                    .contains("NaN"));
            assertFalse(
                FORMATTER.toJson(first)
                    .contains("Infinity"));
            assertTrue(
                FORMATTER.toHazardsCsv(first)
                    .startsWith(WeatherAppFormatter.HAZARDS_HEADER + "\n"));
            assertTrue(
                FORMATTER.toWarningsCsv(first)
                    .startsWith(WeatherAppFormatter.WARNINGS_HEADER + "\n"));
            assertTrue(
                FORMATTER.toVerificationCsv(first)
                    .startsWith(WeatherAppFormatter.VERIFICATION_HEADER + "\n"));
            assertTrue(
                FORMATTER.toHazardsCsv(first)
                    .contains("\n"));
            assertTrue(
                FORMATTER.toVerificationCsv(first)
                    .contains("\nsummary,"));
            Path directory = Files.createTempDirectory("fuzzi-weather-app-hazard-" + preset);
            try {
                List<Path> written = FORMATTER
                    .writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
                assertEquals(preset + " expected 15 files", 15, written.size());
                for (String name : new String[] { "report.txt", "weather-report.txt", "report.json",
                    "effective-config.csv", "timeline.csv", "wind-profile.csv", "tracks.csv", "atmosphere.csv",
                    "grid-profile.csv", "storm-feedback.csv", "surface.csv", "microphysics.csv", "hazards.csv",
                    "warnings.csv", "verification.csv" }) {
                    assertTrue(preset + " missing " + name, Files.exists(directory.resolve(name)));
                }
                String hazardsCsv = read(directory.resolve("hazards.csv"));
                String warningsCsv = read(directory.resolve("warnings.csv"));
                String verificationCsv = read(directory.resolve("verification.csv"));
                assertFalse(hazardsCsv.contains("NaN"));
                assertFalse(warningsCsv.contains("NaN"));
                assertFalse(verificationCsv.contains("NaN"));
                assertCsvColumns(WeatherAppFormatter.HAZARDS_HEADER, hazardsCsv);
                assertCsvColumns(WeatherAppFormatter.WARNINGS_HEADER, warningsCsv);
                assertCsvColumns(WeatherAppFormatter.VERIFICATION_HEADER, verificationCsv);
                assertTrue(verificationCsv.contains("forecast_hit_rate"));
                assertTrue(verificationCsv.contains("forecast_brier_score"));
                assertTrue(verificationCsv.contains("mean_absolute_eta_error_seconds"));
                assertTrue(verificationCsv.contains("warning_brier_score"));
                assertTrue(verificationCsv.contains("forecast_hits"));
            } finally {
                deleteRecursive(directory);
            }
        }
    }

    @Test
    public void disablingNewBackendsRestoresLegacyTwelveFileAndEmptyHazardOutput() throws Exception {
        WeatherAppReport disabled = run(
            "--preset=hazards",
            "--duration=40",
            "--timeline=none",
            "--set",
            "hazard.enabled=false",
            "--set",
            "warning.enabled=false",
            "--set",
            "verification.enabled=false");
        assertEquals("false", row(disabled, "hazard.enabled").effectiveValue());
        assertEquals("override", row(disabled, "hazard.enabled").source());
        assertEquals(
            0,
            disabled.hazards()
                .size());
        assertEquals(
            0,
            disabled.warnings()
                .size());
        assertEquals(
            0,
            disabled.uncertainty()
                .size());
        assertEquals(0, disabled.verification().forecastRecords);
        Path directory = Files.createTempDirectory("fuzzi-weather-app-hazard-disabled");
        try {
            List<Path> written = FORMATTER
                .writeFiles(disabled, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(12, written.size());
            assertFalse(Files.exists(directory.resolve("hazards.csv")));
            assertFalse(Files.exists(directory.resolve("warnings.csv")));
            assertFalse(Files.exists(directory.resolve("verification.csv")));
        } finally {
            deleteRecursive(directory);
        }
        WeatherAppReport smoke = run("--preset=smoke", "--duration=20", "--format=all");
        Path smokeDir = Files.createTempDirectory("fuzzi-weather-app-hazard-smoke");
        try {
            List<Path> written = FORMATTER.writeFiles(smoke, WeatherAppOptions.OutputFormat.ALL, smokeDir.toString());
            assertEquals(7, written.size());
            assertFalse(Files.exists(smokeDir.resolve("hazards.csv")));
            assertFalse(Files.exists(smokeDir.resolve("warnings.csv")));
            assertFalse(Files.exists(smokeDir.resolve("verification.csv")));
        } finally {
            deleteRecursive(smokeDir);
        }
    }

    @Test
    public void verificationWithoutWarningsDoesNotReportWarningMissesAndWritesOnlyEnabledCsvs() throws Exception {
        WeatherAppReport report = run(
            "--preset=hazards",
            "--duration=30",
            "--timeline=none",
            "--format=all",
            "--set",
            "warning.enabled=false");
        assertEquals("false", row(report, "warning.enabled").effectiveValue());
        assertTrue("verification forecasts still recorded", report.verification().forecastRecords > 0);
        assertEquals("no warnings configured means no warning misses", 0, report.verification().warningMisses);
        assertEquals(
            0,
            report.warnings()
                .size());
        assertTrue(
            "observed hazards still recorded",
            !report.hazards()
                .isEmpty());
        Path directory = Files.createTempDirectory("fuzzi-weather-app-hazard-no-warning");
        try {
            List<Path> written = FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(14, written.size());
            assertTrue(Files.exists(directory.resolve("hazards.csv")));
            assertTrue(Files.exists(directory.resolve("verification.csv")));
            assertFalse("warning disabled must not emit warnings.csv", Files.exists(directory.resolve("warnings.csv")));
        } finally {
            deleteRecursive(directory);
        }
    }

    @Test
    public void hazardKnobOverridesAreValidatedAndMapped() {
        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset=hazards", "--duration=30", "--timeline=none", "--set", "hazard.maxHazards=16",
                "--set", "warning.issueCooldownSeconds=45", "--set",
                "verification.uncertaintyHeadingSpreadDegrees=25" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertEquals("16", effective.effectiveValue("hazard.maxHazards"));
        assertEquals(16, effective.hazardConfig().maxHazards);
        assertEquals(45.0D, effective.warningConfig().issueCooldownSeconds, 0.0D);
        assertEquals(25.0D, effective.verificationConfig().uncertaintyHeadingSpreadDegrees, 0.0D);
        WeatherAppReport report = WeatherApp.buildReport(options);
        assertEquals("16", row(report, "hazard.maxHazards").effectiveValue());
        assertEquals("override", row(report, "hazard.maxHazards").source());
        assertEquals("45", row(report, "warning.issueCooldownSeconds").effectiveValue());
        assertEquals("25", row(report, "verification.uncertaintyHeadingSpreadDegrees").effectiveValue());
    }

    private static void assertCsvColumns(String header, String csv) {
        String[] lines = csv.trim()
            .split("\n");
        assertTrue("csv must have header", lines.length >= 1);
        assertEquals(header, lines[0]);
        int expected = header.split(",", -1).length;
        for (int i = 1; i < lines.length; i++) {
            assertEquals(
                "row " + i + " of csv has wrong column count: " + lines[i],
                expected,
                lines[i].split(",", -1).length);
        }
    }

    private static WeatherAppEffectiveConfig.Row row(WeatherAppReport report, String key) {
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            if (key.equals(row.key())) return row;
        }
        throw new AssertionError("missing effective config row " + key);
    }
}
