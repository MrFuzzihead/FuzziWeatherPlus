package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class WeatherAppM63fTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void knobsProvenanceDefaultsAndOverrides() {
        WeatherAppEffectiveConfig base = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            Collections.<String, String>emptyMap());
        assertFalse(base.gridSyncConfig().enabled);
        assertFalse(base.climateDomainConfig().enabled);
        assertEquals("20", base.effectiveValue("gridsync.intervalTicks"));
        assertEquals("512", base.effectiveValue("gridsync.rangeBlocks"));
        assertEquals("8", base.effectiveValue("domains.maxDomains"));
        Map<String, String> overrides = new HashMap<String, String>();
        overrides.put("gridsync.enabled", "true");
        overrides.put("gridsync.maxColumns", "64");
        overrides.put("domains.enabled", "true");
        overrides.put("domains.maxActiveRegions", "4");
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(WeatherAppPreset.BASELINE, overrides);
        assertTrue(effective.gridSyncConfig().enabled);
        assertEquals(64, effective.gridSyncConfig().maxColumns);
        assertTrue(effective.climateDomainConfig().enabled);
        assertEquals(4, effective.climateDomainConfig().maxActiveRegions);
        assertEquals(
            "override",
            effective.rows()
                .stream()
                .filter(r -> "gridsync.enabled".equals(r.key()))
                .findFirst()
                .get()
                .source());
    }

    @Test
    public void schemaM63fSummaryNotesCsvAndLegacyFileCounts() throws Exception {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=smoke", "--duration=10", "--format=all", "--set", "gridsync.enabled=true",
                    "--set", "domains.enabled=true" }));
        String text = FORMATTER.toText(report);
        String json = FORMATTER.toJson(report);
        assertTrue(text.contains("schemaVersion: m6.3f-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3f-weather-app-1\""));
        assertTrue(text.contains("M6.3f world-scale/grid sync"));
        assertTrue(text.contains("gridPersistence:"));
        assertTrue(json.contains("\"m63f\""));
        assertTrue(json.contains("\"gridSyncEnabled\": true"));
        assertTrue(json.contains("\"domainsEnabled\": true"));
        assertTrue(text.contains("never unbounded cell sync"));
        assertTrue(
            FORMATTER.toWorldScaleCsv(report)
                .startsWith(WeatherAppFormatter.WORLD_SCALE_HEADER));
        Path dir = Files.createTempDirectory("fuzzi-weather-app-m63f");
        assertEquals(
            8,
            FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, dir.toString())
                .size());
        assertTrue(Files.exists(dir.resolve("world_scale.csv")));
        WeatherAppReport legacy = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=10", "--format=all" }));
        assertFalse(legacy.m63f().gridSyncEnabled);
        assertFalse(legacy.m63f().domainsEnabled);
        Path legacyDir = Files.createTempDirectory("fuzzi-weather-app-m63f-legacy");
        assertEquals(
            7,
            FORMATTER.writeFiles(legacy, WeatherAppOutputFormatHelper(), legacyDir.toString())
                .size());
        assertFalse(Files.exists(legacyDir.resolve("world_scale.csv")));
        Path climDir = Files.createTempDirectory("fuzzi-weather-app-m63f-clim");
        WeatherAppReport clim = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=climatology", "--duration=12", "--format=all" }));
        assertEquals(
            14,
            FORMATTER.writeFiles(clim, WeatherAppOutputFormatHelper(), climDir.toString())
                .size());
        Path ensDir = Files.createTempDirectory("fuzzi-weather-app-m63f-ens");
        WeatherAppReport ens = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=ensemble", "--duration=20", "--format=all" }));
        assertEquals(
            15,
            FORMATTER.writeFiles(ens, WeatherAppOutputFormatHelper(), ensDir.toString())
                .size());
    }

    private static WeatherAppOptions.OutputFormat WeatherAppOutputFormatHelper() {
        return WeatherAppOptions.OutputFormat.ALL;
    }
}
