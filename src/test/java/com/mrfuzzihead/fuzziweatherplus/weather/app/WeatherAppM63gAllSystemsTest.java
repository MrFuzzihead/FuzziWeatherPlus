package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * M6.3g all-systems coupled headless run: grid, surface, terrain, microphysics/fidelity,
 * synoptic/conservation/resolved,
 * climatology, regimes/ocean/hydrology, hazards/warnings/verification, ensemble/assimilation/calibration/predictive,
 * grid sync/domains and opt-in spatial timeline snapshots enabled together.
 */
public class WeatherAppM63gAllSystemsTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    private static String[] allSystemsArgs(long durationSeconds, long slotSeconds) {
        List<String> args = new ArrayList<String>();
        args.add("--preset=hazards");
        args.add("--duration=" + durationSeconds);
        args.add("--slot-seconds=" + slotSeconds);
        args.add("--spatial-snapshots");
        args.add("--format=all");
        String[][] overrides = { { "grid.enabled", "true" }, { "grid.widthCells", "8" }, { "grid.heightCells", "8" },
            { "grid.cellSizeMeters", "128" }, { "grid.updateIntervalSeconds", "10" }, { "surface.enabled", "true" },
            { "surface.latitudeDegrees", "35" }, { "terrain.enabled", "true" }, { "microphysics.enabled", "true" },
            { "microphysics.fidelityEnabled", "true" }, { "fidelity.enabled", "true" },
            { "climatology.enabled", "true" }, { "regimes.enabled", "true" }, { "ocean.enabled", "true" },
            { "hydrology.enabled", "true" }, { "hazard.enabled", "true" }, { "warning.enabled", "true" },
            { "verification.enabled", "true" }, { "ensemble.enabled", "true" }, { "assimilation.enabled", "true" },
            { "calibration.enabled", "true" }, { "predictive.enabled", "true" }, { "synoptic.enabled", "true" },
            { "conservation.enabled", "true" }, { "resolved.enabled", "true" }, { "gridsync.enabled", "true" },
            { "domains.enabled", "true" }, { "storm.autoSpawn", "true" }, { "weather.daysPerSeason", "1" },
            { "storm.maxStepSeconds", "1.0" } };
        for (String[] override : overrides) {
            args.add("--set");
            args.add(override[0] + "=" + override[1]);
        }
        return args.toArray(new String[0]);
    }

    @Test
    public void allSystemsCoupledRunWritesCompleteDeterministicDiagnosticsAndSpatialFields() throws Exception {
        WeatherAppReport first = WeatherApp.buildReport(WeatherAppOptions.parse(allSystemsArgs(180L, 60L)));
        WeatherAppReport second = WeatherApp.buildReport(WeatherAppOptions.parse(allSystemsArgs(180L, 60L)));
        String json = FORMATTER.toJson(first);
        String text = FORMATTER.toText(first);
        assertEquals(json, FORMATTER.toJson(second));
        assertEquals(text, FORMATTER.toText(second));
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));
        assertTrue(text.contains("schemaVersion: m6.3g-weather-app-1"));
        assertTrue(text.contains("M6.3g per-slot spatial field snapshots (slots=3, rows=75"));

        // Core coupled subsystem summaries.
        WeatherAppReport.M63bSummary baro = first.m63b();
        assertTrue(baro.synopticEnabled);
        assertTrue(baro.conservationEnabled);
        assertTrue(baro.resolvedConvectionEnabled);
        assertTrue(Double.isFinite(baro.dryAirMass) && baro.dryAirMass > 0.0D);
        assertTrue(Double.isFinite(baro.moisture) && baro.moisture >= 0.0D);
        assertTrue(Double.isFinite(baro.thermalEnergy));
        assertTrue(Math.abs(baro.massClosureError) <= 1.0E-6D);
        assertTrue(Math.abs(baro.moistureClosureError) <= 1.0E-6D);
        assertTrue(Math.abs(baro.thermalEnergyClosureError) <= 1.0E-6D);
        assertTrue(first.m63c().fidelityEnabled);
        assertTrue(first.m63c().microphysicsFidelityEnabled);
        assertTrue(first.m63c().climatologyEnabled);
        assertTrue(first.m63d().regimesEnabled);
        assertTrue(first.m63d().oceanEnabled);
        assertTrue(first.m63d().hydrologyEnabled);
        assertTrue(first.m63e().ensembleEnabled);
        assertTrue(first.m63e().assimilationEnabled);
        assertTrue(first.m63e().calibrationEnabled);
        assertTrue(first.m63e().predictiveWarningsEnabled);
        assertTrue(first.m63f().gridSyncEnabled);
        assertTrue(first.m63f().domainsEnabled);

        // Monitor outputs and counters are finite/bounded even with active storms and all systems enabled.
        assertTrue(first.verification().forecastRecords >= 0);
        assertTrue(first.verification().warningRecords >= 0);
        assertRate(
            "forecastHitRate",
            first.verification().forecastHitRate,
            first.verification().forecastHits + first.verification().forecastFalseAlarms);
        assertRate(
            "forecastFalseAlarmRate",
            first.verification().forecastFalseAlarmRate,
            first.verification().forecastHits + first.verification().forecastFalseAlarms);
        assertRate(
            "warningHitRate",
            first.verification().warningHitRate,
            first.verification().warningHits + first.verification().warningFalseAlarms);
        assertRate(
            "warningFalseAlarmRate",
            first.verification().warningFalseAlarmRate,
            first.verification().warningHits + first.verification().warningFalseAlarms);
        for (WeatherAppReport.HazardRow row : first.hazards()) {
            assertFiniteRow(row);
        }
        for (WeatherAppReport.WarningRow row : first.warnings()) {
            assertTrue(Double.isFinite(row.confidence01));
            assertTrue(row.confidence01 >= 0.0D && row.confidence01 <= 1.0D);
            assertTrue(Double.isFinite(row.expiresAtSeconds));
        }
        for (WeatherAppReport.SpatialTimelineRow row : first.spatialTimeline()) {
            assertTrue(Double.isFinite(row.temperatureC));
            assertTrue(Double.isFinite(row.pressureHpa));
            assertTrue(Double.isFinite(row.cloud01));
            assertTrue(Double.isFinite(row.surfaceMoisture01));
            assertTrue(Double.isFinite(row.reflectivityDbz));
        }
        assertEquals(
            3 * 25,
            first.spatialTimeline()
                .size());

        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63g-all");
        List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        String[] expectedFiles = { "report.txt", "weather-report.txt", "report.json", "effective-config.csv",
            "timeline.csv", "wind-profile.csv", "tracks.csv", "atmosphere.csv", "grid-profile.csv",
            "storm-feedback.csv", "surface.csv", "microphysics.csv", "hazards.csv", "warnings.csv", "verification.csv",
            "fidelity.csv", "climatology.csv", "regimes.csv", "ocean.csv", "hydrology.csv", "ensemble.csv",
            "assimilation.csv", "calibration.csv", "predictive_warnings.csv", "world_scale.csv", "baroclinic.csv",
            "conservation.csv", "spatial_timeline.csv" };
        for (String file : expectedFiles) {
            Path path = directory.resolve(file);
            assertTrue("missing output " + file, Files.exists(path));
            assertTrue(written.contains(path));
            assertTrue("empty output " + file, Files.size(path) > 0L);
        }
        assertEquals(expectedFiles.length, written.size());
        String spatialCsv = new String(
            directory.resolve("spatial_timeline.csv")
                .toFile()
                .exists() ? Files.readAllBytes(directory.resolve("spatial_timeline.csv")) : new byte[0],
            StandardCharsets.UTF_8);
        assertTrue(spatialCsv.startsWith(WeatherAppFormatter.SPATIAL_TIMELINE_HEADER));
        assertEquals(1 + 75, spatialCsv.split("\n").length);
    }

    private static void assertRate(String name, double rate, int eventCount) {
        if (eventCount == 0) {
            assertTrue(name + " should be NaN with no events", Double.isNaN(rate));
            return;
        }
        assertTrue(name + " should be finite with events, got " + rate, Double.isFinite(rate));
        assertTrue(name + " should be bounded [0,1], got " + rate, rate >= 0.0D && rate <= 1.0D);
    }

    private static void assertFiniteRow(WeatherAppReport.HazardRow row) {
        for (double value : new double[] { row.intensity01, row.centerX, row.centerZ, row.radiusMeters,
            row.lengthMeters, row.widthMeters, row.bearingDegrees, row.firstObservedAtSeconds,
            row.lastObservedAtSeconds, row.expiresAtSeconds }) {
            assertTrue("non-finite hazard field " + value, Double.isFinite(value));
        }
    }
}
