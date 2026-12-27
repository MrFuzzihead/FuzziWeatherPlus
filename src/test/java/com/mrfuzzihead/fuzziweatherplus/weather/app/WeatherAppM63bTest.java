package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class WeatherAppM63bTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void effectiveConfigExposesM63bKnobsWithLegacyOffDefaultsAndOverrides() {
        WeatherAppEffectiveConfig baseline = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            Collections.<String, String>emptyMap());
        assertFalse(baseline.synopticDynamicsConfig().enabled);
        assertFalse(baseline.conservationConfig().enabled);
        assertFalse(baseline.resolvedConvectionConfig().enabled);
        assertEquals("0.25", baseline.effectiveValue("synoptic.thermalWindCoupling"));
        assertEquals("1.75", baseline.effectiveValue("conservation.maxNormalizedDensity"));
        assertEquals("600", baseline.effectiveValue("resolved.minCapeJPerKg"));

        WeatherAppEffectiveConfig baroclinic = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BAROCLINIC,
            Collections.<String, String>emptyMap());
        assertTrue(baroclinic.synopticDynamicsConfig().enabled);
        assertTrue(baroclinic.conservationConfig().enabled);
        assertTrue(baroclinic.resolvedConvectionConfig().enabled);
        assertEquals(0.02D, baroclinic.synopticDynamicsConfig().pressureTendencyHpaPerSecond, 0.0D);
        assertEquals(300.0D, baroclinic.resolvedConvectionConfig().minCapeJPerKg, 0.0D);

        WeatherAppEffectiveConfig overridden = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BAROCLINIC,
            java.util.Arrays
                .asList("synoptic.thermalWindCoupling=0.4", "conservation.enabled=false", "resolved.minCapeJPerKg=450")
                .stream()
                .collect(
                    java.util.stream.Collectors.toMap(
                        value -> value.substring(0, value.indexOf('=')),
                        value -> value.substring(value.indexOf('=') + 1))));
        assertEquals(0.4D, overridden.synopticDynamicsConfig().thermalWindCoupling, 0.0D);
        assertFalse(overridden.conservationConfig().enabled);
        assertEquals(450.0D, overridden.resolvedConvectionConfig().minCapeJPerKg, 0.0D);
        assertEquals(
            "override",
            overridden.rows()
                .stream()
                .filter(row -> "synoptic.thermalWindCoupling".equals(row.key()))
                .findFirst()
                .get()
                .source());
    }

    @Test
    public void baroclinicPresetRunsDeterministicallyAndWritesCoupledDiagnostics() throws Exception {
        WeatherAppReport first = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=baroclinic", "--duration=12", "--format=all" }));
        WeatherAppReport second = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=baroclinic", "--duration=12", "--format=all" }));
        String text = FORMATTER.toText(first);
        String json = FORMATTER.toJson(first);
        assertTrue(text.contains("schemaVersion: m6.3f-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3f-weather-app-1\""));
        assertTrue(text.contains("M6.3b coupled dynamics"));
        assertTrue(text.contains("resolvedConvection:"));
        assertTrue(json.contains("\"m63b\""));
        assertEquals(text, FORMATTER.toText(second));
        assertEquals(json, FORMATTER.toJson(second));
        WeatherAppReport.M63bSummary summary = first.m63b();
        assertTrue(summary.synopticEnabled);
        assertTrue(summary.conservationEnabled);
        assertTrue(summary.resolvedConvectionEnabled);
        assertTrue("baroclinic waves should exist for seeded pressure systems", summary.baroclinicWaveCount >= 2);
        assertTrue(
            "baroclinic pressure tendency should evolve pressure anomalies",
            summary.totalAbsolutePressureChangeHpa > 0.0D);
        assertTrue(summary.maxWaveStrength01 > 0.0D);
        assertTrue(summary.maxThermalWindMps >= 0.0D);
        assertTrue(summary.resolvedCandidateCount >= 0);
        assertTrue(summary.resolvedTriggerCount > 0);
        assertTrue(summary.resolvedConsumedMoisture >= 0.0D);
        assertTrue(
            "conservation closure should be auditable and near zero",
            Math.abs(summary.massClosureError) < 1.0E-4D && Math.abs(summary.moistureClosureError) < 1.0E-4D
                && Math.abs(summary.thermalEnergyClosureError) < 1.0E-4D);
        assertTrue(Double.isFinite(summary.observerCapeJPerKg));
        assertTrue(summary.observerConvergence01 >= 0.0D && summary.observerConvergence01 <= 1.0D);
        assertTrue(
            FORMATTER.toBaroclinicCsv(first)
                .startsWith(WeatherAppFormatter.BAROCLINIC_HEADER));
        assertTrue(
            FORMATTER.toBaroclinicCsv(first)
                .split("\n").length >= 3);
        assertTrue(
            FORMATTER.toConservationCsv(first)
                .startsWith(WeatherAppFormatter.CONSERVATION_HEADER));

        Path directory = Files.createTempDirectory("fuzzi-weather-app-baroclinic");
        List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        assertEquals(14, written.size());
        assertTrue(Files.exists(directory.resolve("baroclinic.csv")));
        assertTrue(Files.exists(directory.resolve("conservation.csv")));
        String csv = new String(Files.readAllBytes(directory.resolve("conservation.csv")), StandardCharsets.UTF_8);
        assertTrue(csv.contains("candidate_count"));
        assertTrue(csv.contains("true,true,true"));
    }

    @Test
    public void legacySmokePresetKeepsM63bDisabledAndFileCountUnchanged() throws Exception {
        WeatherAppReport report = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=15", "--format=all" }));
        WeatherAppReport.M63bSummary summary = report.m63b();
        assertFalse(summary.synopticEnabled);
        assertFalse(summary.conservationEnabled);
        assertFalse(summary.resolvedConvectionEnabled);
        assertEquals(0, summary.baroclinicWaveCount);
        assertTrue(
            FORMATTER.toText(report)
                .contains("synoptic=off, conservation=off, resolvedConvection=off"));
        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63b-smoke");
        List<Path> written = FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        assertEquals(7, written.size());
        assertFalse(Files.exists(directory.resolve("baroclinic.csv")));
        assertFalse(Files.exists(directory.resolve("conservation.csv")));
    }
}
