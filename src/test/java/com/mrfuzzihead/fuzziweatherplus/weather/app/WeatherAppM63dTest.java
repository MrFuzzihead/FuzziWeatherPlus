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

public class WeatherAppM63dTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void effectiveConfigExposesM63dKnobsDefaultsProvenanceAndOverrides() {
        WeatherAppEffectiveConfig baseline = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            Collections.<String, String>emptyMap());
        assertFalse(baseline.climateRegimeConfig().enabled);
        assertFalse(baseline.oceanMemoryConfig().enabled);
        assertFalse(baseline.hydrologyConfig().enabled);
        assertEquals("1400", baseline.effectiveValue("regimes.ensoPeriodDays"));
        assertEquals("50", baseline.effectiveValue("ocean.mixedLayerDepthMeters"));
        assertEquals("0.35", baseline.effectiveValue("hydrology.runoffFraction"));

        WeatherAppEffectiveConfig preset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.REGIMES,
            Collections.<String, String>emptyMap());
        assertTrue(preset.climateRegimeConfig().enabled);
        assertTrue(preset.oceanMemoryConfig().enabled);
        assertTrue(preset.hydrologyConfig().enabled);
        assertEquals(0.35D, preset.oceanMemoryConfig().currentSpeedMps, 0.0D);
        assertEquals(0.40D, preset.hydrologyConfig().runoffFraction, 0.0D);

        Map<String, String> overrides = new HashMap<String, String>();
        overrides.put("regimes.ensoPeriodDays", "700");
        overrides.put("ocean.currentSpeedMps", "0.75");
        overrides.put("hydrology.runoffFraction", "0.8");
        WeatherAppEffectiveConfig overridden = new WeatherAppEffectiveConfig(WeatherAppPreset.REGIMES, overrides);
        assertEquals(700.0D, overridden.climateRegimeConfig().ensoPeriodDays, 0.0D);
        assertEquals(0.75D, overridden.oceanMemoryConfig().currentSpeedMps, 0.0D);
        assertEquals(0.8D, overridden.hydrologyConfig().runoffFraction, 0.0D);
        assertEquals(
            "override",
            overridden.rows()
                .stream()
                .filter(row -> "regimes.ensoPeriodDays".equals(row.key()))
                .findFirst()
                .get()
                .source());
    }

    @Test
    public void regimesPresetRunsDeterministicallyAndWritesM63dDiagnostics() throws Exception {
        WeatherAppReport first = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=regimes", "--duration=30", "--format=all" }));
        WeatherAppReport second = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=regimes", "--duration=30", "--format=all" }));
        String text = FORMATTER.toText(first);
        String json = FORMATTER.toJson(first);
        assertTrue(text.contains("schemaVersion: m6.3f-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3f-weather-app-1\""));
        assertTrue(text.contains("M6.3d backend seasons/regimes"));
        assertTrue(text.contains("  ocean: enabled=on"));
        assertTrue(text.contains("  hydrology: enabled=on"));
        assertTrue(json.contains("\"m63d\""));
        assertTrue(json.contains("\"regimesEnabled\": true"));
        assertTrue(json.contains("\"oceanEnabled\": true"));
        assertTrue(json.contains("\"hydrologyEnabled\": true"));
        assertTrue(text.contains("deterministic design proxy only, no observational data"));
        assertTrue(text.contains("not a full ocean PDE"));
        assertTrue(text.contains("no Minecraft block/fluid/damage/crop/soil gameplay"));
        assertTrue(text.contains("no gameplay/crop/HUD/Serene Seasons effect"));
        assertEquals(text, FORMATTER.toText(second));
        assertEquals(json, FORMATTER.toJson(second));

        WeatherAppReport.M63dSummary summary = first.m63d();
        assertTrue(summary.seasonName != null && !summary.seasonName.isEmpty());
        assertTrue(summary.seasonIndex >= 0 && summary.seasonIndex <= 3);
        assertTrue(summary.seasonProgress01 >= 0.0D && summary.seasonProgress01 <= 1.0D);
        assertTrue(summary.regimesEnabled);
        assertTrue(summary.oceanEnabled);
        assertTrue(summary.hydrologyEnabled);
        assertTrue(summary.ensoIndex >= -1.0D && summary.ensoIndex <= 1.0D);
        assertTrue(summary.naoIndex >= -1.0D && summary.naoIndex <= 1.0D);
        assertTrue(summary.monsoonIndex >= 0.0D && summary.monsoonIndex <= 1.0D);
        assertTrue(summary.blocking01 >= 0.0D && summary.blocking01 <= 1.0D);
        assertTrue(summary.stormFrequencyMultiplier >= 0.25D && summary.stormFrequencyMultiplier <= 2.0D);
        assertTrue(summary.wetDryIndex >= -1.0D && summary.wetDryIndex <= 1.0D);
        assertTrue(Double.isFinite(summary.meanSstAnomalyC));
        assertTrue(summary.maxAbsSstAnomalyC >= 0.0D);
        assertTrue(Double.isFinite(summary.meanOceanHeatTransport01));
        assertTrue(summary.maxOceanCurrentMps >= 0.0D);
        assertTrue(summary.maxLandOceanRecycling01 >= 0.0D);
        assertTrue(Double.isFinite(summary.meanRunoff01));
        assertTrue(summary.maxRunoff01 >= 0.0D);
        assertTrue(Double.isFinite(summary.maxRiverFlow01));
        assertTrue(Double.isFinite(summary.maxFloodStorage01));
        assertTrue(summary.maxWetSpellSeconds >= 0.0D);
        assertTrue(summary.maxDrySpellSeconds >= 0.0D);
        assertTrue(
            FORMATTER.toRegimesCsv(first)
                .startsWith(WeatherAppFormatter.REGIMES_HEADER));
        assertTrue(
            FORMATTER.toOceanCsv(first)
                .startsWith(WeatherAppFormatter.OCEAN_HEADER));
        assertTrue(
            FORMATTER.toHydrologyCsv(first)
                .startsWith(WeatherAppFormatter.HYDROLOGY_HEADER));

        Path directory = Files.createTempDirectory("fuzzi-weather-app-m63d");
        java.util.List<Path> written = FORMATTER
            .writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
        assertEquals(15, written.size());
        assertTrue(Files.exists(directory.resolve("regimes.csv")));
        assertTrue(Files.exists(directory.resolve("ocean.csv")));
        assertTrue(Files.exists(directory.resolve("hydrology.csv")));
        String regimesCsv = new String(
            Files.readAllBytes(directory.resolve("regimes.csv")),
            java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(regimesCsv.contains("true"));
    }

    @Test
    public void legacySmokeAndExistingPresetsKeepM63dDisabledAndUnchangedFileCounts() throws Exception {
        WeatherAppReport smoke = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=10", "--format=all" }));
        WeatherAppReport.M63dSummary summary = smoke.m63d();
        assertFalse(summary.regimesEnabled);
        assertFalse(summary.oceanEnabled);
        assertFalse(summary.hydrologyEnabled);
        assertEquals(1.0D, summary.stormFrequencyMultiplier, 0.0D);
        assertEquals(0.0D, summary.ensoIndex, 0.0D);
        assertEquals(0.0D, summary.maxAbsSstAnomalyC, 0.0D);
        assertEquals(0.0D, summary.maxRunoff01, 0.0D);
        Path dir = Files.createTempDirectory("fuzzi-weather-app-m63d-smoke");
        java.util.List<Path> written = FORMATTER.writeFiles(smoke, WeatherAppOptions.OutputFormat.ALL, dir.toString());
        assertEquals(7, written.size());
        assertFalse(Files.exists(dir.resolve("regimes.csv")));
        assertFalse(Files.exists(dir.resolve("ocean.csv")));
        assertFalse(Files.exists(dir.resolve("hydrology.csv")));

        Path climatologyDir = Files.createTempDirectory("fuzzi-weather-app-m63d-clim");
        WeatherAppReport climatology = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=climatology", "--duration=12", "--format=all" }));
        assertEquals(
            14,
            FORMATTER.writeFiles(climatology, WeatherAppOptions.OutputFormat.ALL, climatologyDir.toString())
                .size());
        assertFalse(Files.exists(climatologyDir.resolve("regimes.csv")));
    }
}
