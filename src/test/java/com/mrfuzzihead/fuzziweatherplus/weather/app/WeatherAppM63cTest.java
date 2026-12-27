package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.Test;

public class WeatherAppM63cTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void effectiveConfigExposesM63cKnobsWithLegacyOffDefaultsAndOverrides() {
        WeatherAppEffectiveConfig baseline = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            java.util.Collections.<String, String>emptyMap());
        assertFalse(baseline.stormFidelityConfig().enabled);
        assertFalse(baseline.stormClimatologyConfig().enabled);
        assertFalse(baseline.microphysicsConfig().fidelityEnabled);
        assertEquals("0.55", baseline.effectiveValue("fidelity.lpMoistureMax01"));
        assertEquals("90", baseline.effectiveValue("climatology.seasonPeriodDays"));
        assertEquals("80", baseline.effectiveValue("microphysics.maxHailDiameterMm"));

        WeatherAppEffectiveConfig preset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.CLIMATOLOGY,
            java.util.Collections.<String, String>emptyMap());
        assertTrue(preset.stormFidelityConfig().enabled);
        assertTrue(preset.stormClimatologyConfig().enabled);
        assertTrue(preset.microphysicsConfig().fidelityEnabled);
        assertTrue(preset.stormFidelityConfig().cyclicTornadogenesisEnabled);
        assertEquals(5, preset.stormFidelityConfig().tornadoFunnelSegments);

        java.util.Map<String, String> overrides = new java.util.HashMap<String, String>();
        overrides.put("fidelity.cyclicTornadogenesisEnabled", "false");
        overrides.put("climatology.baseSpawnIntervalSeconds", "45");
        overrides.put("microphysics.maxHailDiameterMm", "66");
        WeatherAppEffectiveConfig overridden = new WeatherAppEffectiveConfig(WeatherAppPreset.CLIMATOLOGY, overrides);
        assertFalse(overridden.stormFidelityConfig().cyclicTornadogenesisEnabled);
        assertEquals(45.0D, overridden.stormClimatologyConfig().baseSpawnIntervalSeconds, 0.0D);
        assertEquals(66.0D, overridden.microphysicsConfig().maxHailDiameterMm, 0.0D);
        assertEquals(
            "override",
            overridden.rows()
                .stream()
                .filter(row -> "climatology.baseSpawnIntervalSeconds".equals(row.key()))
                .findFirst()
                .get()
                .source());
    }

    @Test
    public void climatologyPresetRunsDeterministicallyAndWritesM63cDiagnostics() throws Exception {
        WeatherAppReport first = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=climatology", "--duration=12", "--format=all" }));
        WeatherAppReport second = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=climatology", "--duration=12", "--format=all" }));
        String text = FORMATTER.toText(first);
        String json = FORMATTER.toJson(first);
        assertTrue(text.contains("schemaVersion: m6.3e-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3e-weather-app-1\""));
        assertTrue(text.contains("M6.3c fidelity/climatology"));
        assertTrue(text.contains("climatology:"));
        assertTrue(json.contains("\"m63c\""));
        assertTrue(text.contains("not historical storm-track data or operational forecast skill"));
        assertEquals(text, FORMATTER.toText(second));
        assertEquals(json, FORMATTER.toJson(second));
        WeatherAppReport.M63cSummary summary = first.m63c();
        assertTrue(summary.fidelityEnabled);
        assertTrue(summary.climatologyEnabled);
        assertTrue(summary.microphysicsFidelityEnabled);
        assertTrue(Double.isFinite(summary.season01) && summary.season01 >= 0.0D && summary.season01 <= 1.0D);
        assertTrue(Double.isFinite(summary.regime01) && summary.regime01 >= 0.0D && summary.regime01 <= 1.0D);
        assertTrue(summary.spawnIntervalSeconds > 0.0D);
        assertTrue(summary.hailPropensity01 >= 0.0D && summary.hailPropensity01 <= 1.0D);
        assertTrue(summary.tornadoPropensity01 >= 0.0D && summary.tornadoPropensity01 <= 1.0D);
        assertTrue(summary.longRunSpawnCount >= 0L);
        assertTrue(summary.longRunTornadoCount >= 0L);
        assertTrue(Double.isFinite(summary.gridMaxHailDiameterMm));
        assertTrue(Double.isFinite(summary.meanPrecipitationEfficiency01));
        assertTrue(
            FORMATTER.toFidelityCsv(first)
                .startsWith(WeatherAppFormatter.FIDELITY_HEADER));
        assertTrue(
            FORMATTER.toClimatologyCsv(first)
                .startsWith(WeatherAppFormatter.CLIMATOLOGY_HEADER));

        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63c");
        List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        assertEquals(14, written.size());
        assertTrue(Files.exists(directory.resolve("fidelity.csv")));
        assertTrue(Files.exists(directory.resolve("climatology.csv")));
        String fidelityCsv = new String(
            Files.readAllBytes(directory.resolve("fidelity.csv")),
            java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(fidelityCsv.contains("microphysics_fidelity_enabled"));
    }

    @Test
    public void legacySmokePresetKeepsM63cDisabledAndFileCountsUnchanged() throws Exception {
        WeatherAppReport report = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=10", "--format=all" }));
        WeatherAppReport.M63cSummary summary = report.m63c();
        assertFalse(summary.fidelityEnabled);
        assertFalse(summary.climatologyEnabled);
        assertFalse(summary.microphysicsFidelityEnabled);
        assertEquals(0L, summary.longRunSpawnCount);
        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63c-smoke");
        List<Path> written = FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        assertEquals(7, written.size());
        assertFalse(Files.exists(directory.resolve("fidelity.csv")));
        assertFalse(Files.exists(directory.resolve("climatology.csv")));
    }
}
