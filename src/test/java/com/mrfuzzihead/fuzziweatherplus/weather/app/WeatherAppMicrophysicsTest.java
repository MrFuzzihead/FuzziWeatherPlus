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
import java.util.stream.Stream;

import org.junit.Test;

public class WeatherAppMicrophysicsTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void newMicrophysicsPresetsAreEnabledFiniteStableAndWriteTwelveFiles() throws Exception {
        WeatherAppPreset[] presets = { WeatherAppPreset.WARMRAIN, WeatherAppPreset.SNOWICE, WeatherAppPreset.GRAUPEL,
            WeatherAppPreset.EVAPORATION };
        for (WeatherAppPreset preset : presets) {
            String[] args = { "--preset=" + preset.flagName(), "--format=all" };
            WeatherAppReport first = WeatherApp.buildReport(WeatherAppOptions.parse(args));
            WeatherAppReport second = WeatherApp.buildReport(WeatherAppOptions.parse(args));
            WeatherAppReport.GridSummary g = first.grid();

            assertTrue(preset.flagName() + " grid enabled", g.enabled);
            assertTrue(preset.flagName() + " grid active", g.active);
            assertTrue(preset.flagName() + " microphysics enabled", g.microphysicsEnabled);
            assertTrue(preset.flagName() + " surface enabled", g.surfaceEnabled);
            assertTrue(preset.flagName() + " terrain disabled", !g.terrainEnabled);

            assertFinite(g.meanCloudLiquid01, "meanCloudLiquid01");
            assertFinite(g.meanCloudIce01, "meanCloudIce01");
            assertFinite(g.maxRain01, "maxRain01");
            assertFinite(g.maxSnow01, "maxSnow01");
            assertFinite(g.maxGraupel01, "maxGraupel01");
            assertFinite(g.meanPrecipitationFlux01, "meanPrecipitationFlux01");
            assertFinite(g.maxPrecipitationFlux01, "maxPrecipitationFlux01");
            assertFinite(g.maxSurfaceRainRate01, "maxSurfaceRainRate01");
            assertFinite(g.maxSurfaceSnowRate01, "maxSurfaceSnowRate01");
            assertFinite(g.meanReflectivityDbz, "meanReflectivityDbz");
            assertFinite(g.maxReflectivityDbz, "maxReflectivityDbz");
            assertFinite(g.meanFreezingLevelMeters, "meanFreezingLevelMeters");
            assertFinite(g.minFreezingLevelMeters, "minFreezingLevelMeters");
            assertFinite(g.maxFreezingLevelMeters, "maxFreezingLevelMeters");
            assertFinite(g.meanSnowLevelMeters, "meanSnowLevelMeters");
            assertFinite(g.meanSubCloudEvaporation01, "meanSubCloudEvaporation01");
            assertFinite(g.maxSubCloudEvaporation01, "maxSubCloudEvaporation01");
            assertFinite(g.meanPrecipitationEfficiency01, "meanPrecipitationEfficiency01");
            assertFinite(g.maxPrecipitationEfficiency01, "maxPrecipitationEfficiency01");
            assertTrue(
                "min <= mean <= max freezing level",
                g.minFreezingLevelMeters <= g.meanFreezingLevelMeters
                    && g.meanFreezingLevelMeters <= g.maxFreezingLevelMeters);
            assertTrue(
                "precip efficiency in [0,1]",
                g.meanPrecipitationEfficiency01 >= 0.0D && g.meanPrecipitationEfficiency01 <= 1.0D
                    && g.maxPrecipitationEfficiency01 >= 0.0D
                    && g.maxPrecipitationEfficiency01 <= 1.0D);

            assertEquals(
                8,
                first.gridProfile()
                    .size());
            for (WeatherAppReport.GridLevelRow row : first.gridProfile()) {
                assertTrue(row.microphysicsEnabled);
                assertFinite(row.cloudLiquid01, "cloudLiquid01");
                assertFinite(row.cloudIce01, "cloudIce01");
                assertFinite(row.rain01, "rain01");
                assertFinite(row.snow01, "snow01");
                assertFinite(row.graupel01, "graupel01");
                assertFinite(row.columnPrecipitationFlux01, "columnPrecipitationFlux01");
                assertFinite(row.columnSurfaceRainRate01, "columnSurfaceRainRate01");
                assertFinite(row.columnSurfaceSnowRate01, "columnSurfaceSnowRate01");
                assertFinite(row.columnReflectivityDbz, "columnReflectivityDbz");
                assertFinite(row.columnFreezingLevelMeters, "columnFreezingLevelMeters");
                assertFinite(row.columnSnowLevelMeters, "columnSnowLevelMeters");
                assertFinite(row.columnSubCloudEvaporation01, "columnSubCloudEvaporation01");
                assertFinite(row.columnPrecipitationEfficiency01, "columnPrecipitationEfficiency01");
                assertTrue(row.columnSnowLevelMeters <= row.columnFreezingLevelMeters);
            }

            assertEquals(
                1,
                first.timeline()
                    .size());
            WeatherAppReport.TimelineSlot slot = first.timeline()
                .get(0);
            assertEquals(300, slot.sampleCount);
            assertFinite(slot.maxRain01, "timeline maxRain01");
            assertFinite(slot.maxSnow01, "timeline maxSnow01");
            assertFinite(slot.maxGraupel01, "timeline maxGraupel01");
            assertFinite(slot.maxReflectivityDbz, "timeline maxReflectivityDbz");
            assertFinite(slot.maxSubCloudEvaporation01, "timeline maxSubCloudEvaporation01");
            assertFinite(slot.meanPrecipitationEfficiency01, "timeline meanPrecipitationEfficiency01");
            assertFinite(slot.minFreezingLevelMeters, "timeline minFreezingLevelMeters");
            assertFinite(slot.maxFreezingLevelMeters, "timeline maxFreezingLevelMeters");
            assertTrue(slot.minFreezingLevelMeters <= slot.maxFreezingLevelMeters);

            String text = FORMATTER.toText(first);
            String json = FORMATTER.toJson(first);
            assertTrue(text.contains("microphysics (enabled):"));
            assertTrue(text.contains("status=enabled"));
            assertTrue(json.contains("\"microphysics\": {"));
            assertTrue(json.contains("\"microphysicsEnabled\": true"));
            assertFalse(json.contains("NaN"));
            assertFalse(json.contains("Infinity"));
            assertFalse(text.contains("NaN"));
            assertFalse(text.contains("Infinity"));

            assertEquals(text, FORMATTER.toText(second));
            assertEquals(json, FORMATTER.toJson(second));
            assertEquals(FORMATTER.toEffectiveConfigCsv(first), FORMATTER.toEffectiveConfigCsv(second));
            assertEquals(FORMATTER.toTimelineCsv(first), FORMATTER.toTimelineCsv(second));
            assertEquals(FORMATTER.toWindProfileCsv(first), FORMATTER.toWindProfileCsv(second));
            assertEquals(FORMATTER.toTracksCsv(first), FORMATTER.toTracksCsv(second));
            assertEquals(FORMATTER.toAtmosphereCsv(first), FORMATTER.toAtmosphereCsv(second));
            assertEquals(FORMATTER.toGridProfileCsv(first), FORMATTER.toGridProfileCsv(second));
            assertEquals(FORMATTER.toStormFeedbackCsv(first), FORMATTER.toStormFeedbackCsv(second));
            assertEquals(FORMATTER.toSurfaceCsv(first), FORMATTER.toSurfaceCsv(second));
            assertEquals(FORMATTER.toMicrophysicsCsv(first), FORMATTER.toMicrophysicsCsv(second));

            String microCsv = FORMATTER.toMicrophysicsCsv(first);
            assertTrue(microCsv.startsWith(WeatherAppFormatter.MICROPHYSICS_HEADER + "\n"));
            assertEquals(2, microCsv.split("\n").length);
            assertFalse(microCsv.contains("NaN"));

            Path directory = Files.createTempDirectory("fuzzi-weather-app-micro-" + preset.flagName());
            try {
                List<Path> written = FORMATTER
                    .writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
                assertEquals(12, written.size());
                for (String name : new String[] { "report.txt", "weather-report.txt", "report.json",
                    "effective-config.csv", "timeline.csv", "wind-profile.csv", "tracks.csv", "atmosphere.csv",
                    "grid-profile.csv", "storm-feedback.csv", "surface.csv", "microphysics.csv" }) {
                    assertTrue("missing " + name, Files.exists(directory.resolve(name)));
                }
                String writtenMicro = read(directory.resolve("microphysics.csv"));
                assertTrue(writtenMicro.startsWith(WeatherAppFormatter.MICROPHYSICS_HEADER + "\n"));
                assertTrue(writtenMicro.contains("\ntrue,"));
                String gridProfile = read(directory.resolve("grid-profile.csv"));
                assertTrue(gridProfile.startsWith(WeatherAppFormatter.GRID_PROFILE_HEADER + "\n"));
                assertFalse(gridProfile.contains("NaN"));
                String timeline = read(directory.resolve("timeline.csv"));
                assertTrue(timeline.startsWith(WeatherAppFormatter.TIMELINE_HEADER + "\n"));
                assertFalse(timeline.contains("NaN"));
            } finally {
                deleteRecursive(directory);
            }
        }
    }

    @Test
    public void warmRainPresetProducesRainLiquidCloudAndEfficiency() {
        WeatherAppReport report = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=warmrain" }));
        WeatherAppReport.GridSummary g = report.grid();
        assertTrue(g.microphysicsEnabled);
        assertTrue("maxRain01=" + g.maxRain01, g.maxRain01 > 0.0D);
        assertTrue("meanCloudLiquid01=" + g.meanCloudLiquid01, g.meanCloudLiquid01 > 0.0D);
        assertTrue("maxReflectivityDbz=" + g.maxReflectivityDbz, g.maxReflectivityDbz > 0.0D);
        assertTrue("maxSurfaceRainRate01=" + g.maxSurfaceRainRate01, g.maxSurfaceRainRate01 > 0.0D);
        assertTrue(
            "precipitation efficiency=" + g.meanPrecipitationEfficiency01,
            g.meanPrecipitationEfficiency01 > 0.0D && g.meanPrecipitationEfficiency01 <= 1.0D);
        assertTrue(
            "maxPrecipitationEfficiency01=" + g.maxPrecipitationEfficiency01,
            g.maxPrecipitationEfficiency01 > 0.0D && g.maxPrecipitationEfficiency01 <= 1.0D);
        assertTrue(
            "meanCloudLiquid01 should exceed meanCloudIce01 in warm rain: liquid=" + g.meanCloudLiquid01
                + " ice="
                + g.meanCloudIce01,
            g.meanCloudLiquid01 > g.meanCloudIce01);
        assertTrue(
            "surface precipitation should be rain, not snow: rain=" + g.maxSurfaceRainRate01
                + " snow="
                + g.maxSurfaceSnowRate01,
            g.maxSurfaceRainRate01 > 0.0D && g.maxSurfaceSnowRate01 == 0.0D);
        assertTrue(
            "rain should dominate graupel: rain=" + g.maxRain01 + " graupel=" + g.maxGraupel01,
            g.maxRain01 > g.maxGraupel01);
        assertTrue(
            "warm surface temperature=" + report.current().temperatureCelsius,
            report.current().temperatureCelsius > 10.0D);
        assertTrue("surface moisture=" + g.meanSurfaceMoisture01, g.meanSurfaceMoisture01 > 0.0D);
    }

    @Test
    public void snowIcePresetProducesSnowCloudIceAccumulationAndLevels() {
        WeatherAppReport report = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=snowice" }));
        WeatherAppReport.GridSummary g = report.grid();
        assertTrue(g.microphysicsEnabled);
        assertTrue("maxSnow01=" + g.maxSnow01, g.maxSnow01 > 0.0D);
        assertTrue("meanCloudIce01=" + g.meanCloudIce01, g.meanCloudIce01 > 0.0D);
        assertTrue("maxSurfaceSnowRate01=" + g.maxSurfaceSnowRate01, g.maxSurfaceSnowRate01 > 0.0D);
        assertTrue("maxSnowDepthMeters=" + g.maxSnowDepthMeters, g.maxSnowDepthMeters > 0.0D);
        assertTrue(
            "snowLevel <= freezingLevel: snow=" + g.meanSnowLevelMeters + " freeze=" + g.meanFreezingLevelMeters,
            g.meanSnowLevelMeters <= g.meanFreezingLevelMeters);
        assertTrue("maxReflectivityDbz=" + g.maxReflectivityDbz, g.maxReflectivityDbz > 0.0D);
        assertTrue(
            "surface rain should be zero in cold snow scenario: " + g.maxSurfaceRainRate01,
            g.maxSurfaceRainRate01 == 0.0D);
        assertTrue(
            "cold surface temperature=" + report.current().temperatureCelsius,
            report.current().temperatureCelsius <= 0.0D);
    }

    @Test
    public void graupelPresetProducesGraupelSnowAndReflectivity() {
        WeatherAppReport report = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=graupel" }));
        WeatherAppReport.GridSummary g = report.grid();
        assertTrue(g.microphysicsEnabled);
        assertTrue("maxGraupel01=" + g.maxGraupel01, g.maxGraupel01 > 0.0D);
        assertTrue("maxSnow01=" + g.maxSnow01, g.maxSnow01 > 0.0D);
        assertTrue("maxReflectivityDbz=" + g.maxReflectivityDbz, g.maxReflectivityDbz > 0.0D);
        assertTrue("maxSnowDepthMeters=" + g.maxSnowDepthMeters, g.maxSnowDepthMeters > 0.0D);
        assertTrue("graupel fraction in [0,1]: " + g.maxGraupel01, g.maxGraupel01 <= 1.0D);
        assertTrue(
            "cool mixed-phase surface temperature=" + report.current().temperatureCelsius,
            report.current().temperatureCelsius < 0.0D && report.current().temperatureCelsius > -15.0D);
        assertFalse(
            FORMATTER.toJson(report)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(report)
                .contains("Infinity"));
    }

    @Test
    public void evaporationPresetEvaporatesCoolsOrMoistensAndDiffersWhenDisabled() {
        WeatherAppReport evap = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=evaporation" }));
        WeatherAppReport noEvap = WeatherApp.buildReport(
            WeatherAppOptions
                .parse(new String[] { "--preset=evaporation", "--set", "microphysics.evaporationPerSecond=0" }));

        WeatherAppReport.GridSummary g = evap.grid();
        assertTrue(g.microphysicsEnabled);
        assertTrue("maxSubCloudEvaporation01=" + g.maxSubCloudEvaporation01, g.maxSubCloudEvaporation01 > 0.0D);
        assertTrue("meanSubCloudEvaporation01=" + g.meanSubCloudEvaporation01, g.meanSubCloudEvaporation01 > 0.0D);
        assertFinite(g.meanSubCloudEvaporation01, "mean evaporation");
        assertFinite(evap.current().temperatureCelsius, "current temperature");
        assertFinite(g.maxReflectivityDbz, "max reflectivity");
        assertTrue(
            "no-evaporation run should have zero sub-cloud evaporation: " + noEvap.grid().maxSubCloudEvaporation01,
            noEvap.grid().maxSubCloudEvaporation01 == 0.0D);

        // Evaporation removes precipitation before fallout: lower reflectivity, flux and efficiency.
        assertTrue(
            "evaporation should lower max reflectivity: evap=" + g.maxReflectivityDbz
                + " noEvap="
                + noEvap.grid().maxReflectivityDbz,
            g.maxReflectivityDbz < noEvap.grid().maxReflectivityDbz);
        assertTrue(
            "evaporation should lower mean precipitation flux: evap=" + g.meanPrecipitationFlux01
                + " noEvap="
                + noEvap.grid().meanPrecipitationFlux01,
            g.meanPrecipitationFlux01 < noEvap.grid().meanPrecipitationFlux01);
        assertTrue(
            "evaporation should lower precipitation efficiency: evap=" + g.meanPrecipitationEfficiency01
                + " noEvap="
                + noEvap.grid().meanPrecipitationEfficiency01,
            g.meanPrecipitationEfficiency01 < noEvap.grid().meanPrecipitationEfficiency01);
        assertTrue(
            "evaporation should not warm the observer: evap=" + evap.current().temperatureCelsius
                + " noEvap="
                + noEvap.current().temperatureCelsius,
            evap.current().temperatureCelsius <= noEvap.current().temperatureCelsius);
        assertTrue(
            "evaporation run should be distinctly drier in precipitation or reflector",
            g.maxPrecipitationFlux01 < noEvap.grid().maxPrecipitationFlux01);

        WeatherAppReport.TimelineSlot slot = evap.timeline()
            .get(0);
        assertTrue(
            "timeline maxSubCloudEvaporation01=" + slot.maxSubCloudEvaporation01,
            slot.maxSubCloudEvaporation01 > 0.0D);
        assertFinite(slot.meanPrecipitationEfficiency01, "timeline efficiency");
        assertFalse(
            FORMATTER.toJson(evap)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(evap)
                .contains("Infinity"));
    }

    @Test
    public void microphysicsOverridesProvenanceCanonicalizationAndValidation() throws Exception {
        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset=baseline", "--duration=10", "--set", "microphysics.enabled=true", "--set",
                "microphysics.rimingPerSecond=0.20", "--set", "microphysics.graupelFraction=0.60", "--set",
                "microphysics.evaporationPerSecond=0.2", "--set", "microphysics.freezingLevelC=-2.5" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertEquals("true", effective.effectiveValue("microphysics.enabled"));
        assertEquals("override", row(effective, "microphysics.enabled").source());
        assertEquals("false", row(effective, "microphysics.enabled").defaultValue());
        assertEquals("0.2", row(effective, "microphysics.rimingPerSecond").effectiveValue());
        assertEquals("0.02", row(effective, "microphysics.rimingPerSecond").defaultValue());
        assertEquals("0.6", row(effective, "microphysics.graupelFraction").effectiveValue());
        assertEquals("-2.5", row(effective, "microphysics.freezingLevelC").effectiveValue());
        assertEquals("0.02", row(effective, "microphysics.autoconversionPerSecond").defaultValue());
        assertEquals("default", row(effective, "microphysics.autoconversionPerSecond").source());
        assertEquals("0.1", row(effective, "microphysics.precipitationEfficiencyCloudScale").defaultValue());
        assertEquals("1", row(effective, "microphysics.maxHydrometeor01").defaultValue());
        assertEquals("300", row(effective, "microphysics.snowLevelOffsetMeters").defaultValue());
        assertNotNull(row(effective, "microphysics.evaporationMoisteningGain").unit());
        assertNotNull(row(effective, "microphysics.evaporationMoisteningGain").range());
        assertNotNull(row(effective, "microphysics.evaporationMoisteningGain").description());

        assertTrue(effective.microphysicsConfig().enabled);
        assertEquals(0.20D, effective.microphysicsConfig().rimingPerSecond, 0.0D);
        assertEquals(0.60D, effective.microphysicsConfig().graupelFraction, 0.0D);
        assertEquals(-2.5D, effective.microphysicsConfig().freezingLevelC, 0.0D);

        WeatherAppEffectiveConfig warmRain = new WeatherAppEffectiveConfig(
            WeatherAppPreset.WARMRAIN,
            Collections.<String, String>emptyMap());
        WeatherAppEffectiveConfig.Row presetEnabled = row(warmRain, "microphysics.enabled");
        assertEquals("true", presetEnabled.effectiveValue());
        assertEquals("preset", presetEnabled.source());
        assertEquals("false", presetEnabled.defaultValue());
        assertEquals("true", presetEnabled.presetValue());
        WeatherAppEffectiveConfig baseline = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            Collections.<String, String>emptyMap());
        assertEquals("false", row(baseline, "microphysics.enabled").effectiveValue());
        assertEquals("default", row(baseline, "microphysics.enabled").source());

        // Deterministic insertion order across registry runs.
        assertEquals(
            WarmRows.order(effective),
            WarmRows.order(new WeatherAppEffectiveConfig(options.presetDefinition(), options.overrides())));

        // Invalid keys and ranges fail parsing.
        expectIllegal(new String[] { "--set", "microphysics.unknown=1" });
        expectIllegal(new String[] { "--set", "microphysics.autoconversionPerSecond=0.3" });
        expectIllegal(new String[] { "--set", "microphysics.autoconversionThreshold=0.9" });
        expectIllegal(new String[] { "--set", "microphysics.accretionPerSecond=-0.1" });
        expectIllegal(new String[] { "--set", "microphysics.meltingPerSecond=0.6" });
        expectIllegal(new String[] { "--set", "microphysics.freezingPerSecond=0.6" });
        expectIllegal(new String[] { "--set", "microphysics.rimingPerSecond=0.4" });
        expectIllegal(new String[] { "--set", "microphysics.graupelFraction=1.5" });
        expectIllegal(new String[] { "--set", "microphysics.coldPhaseRangeC=0.5" });
        expectIllegal(new String[] { "--set", "microphysics.fallSpeedRainMps=0.1" });
        expectIllegal(new String[] { "--set", "microphysics.fallSpeedSnowMps=20" });
        expectIllegal(new String[] { "--set", "microphysics.fallSpeedGraupelMps=0.1" });
        expectIllegal(new String[] { "--set", "microphysics.evaporationPerSecond=0.5" });
        expectIllegal(new String[] { "--set", "microphysics.evaporationRhThreshold=1.2" });
        expectIllegal(new String[] { "--set", "microphysics.evaporationCoolingCPerFraction=50" });
        expectIllegal(new String[] { "--set", "microphysics.evaporationMoisteningGain=5" });
        expectIllegal(new String[] { "--set", "microphysics.meltingTempScaleC=0.5" });
        expectIllegal(new String[] { "--set", "microphysics.freezingLevelC=-20" });
        expectIllegal(new String[] { "--set", "microphysics.snowLevelOffsetMeters=4000" });
        expectIllegal(new String[] { "--set", "microphysics.reflectivityRainCoeff=-1" });
        expectIllegal(new String[] { "--set", "microphysics.reflectivitySnowCoeff=3000" });
        expectIllegal(new String[] { "--set", "microphysics.reflectivityGraupelCoeff=4000" });
        expectIllegal(new String[] { "--set", "microphysics.maxReflectivityDbz=5" });
        expectIllegal(new String[] { "--set", "microphysics.maxHydrometeor01=0.05" });
        expectIllegal(new String[] { "--set", "microphysics.stormSeedFractionPerSecond=0.8" });
        expectIllegal(new String[] { "--set", "microphysics.precipitationEfficiencyCloudScale=0" });
        expectIllegal(new String[] { "--set", "microphysics.enabled=maybe" });

        // CLI returns exit code 2 for invalid microphysics overrides.
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBytes, true, "UTF-8");
        PrintStream err = new PrintStream(errBytes, true, "UTF-8");
        int code = WeatherAppRunner.run(new String[] { "--set", "microphysics.rimingPerSecond=99" }, out, err);
        assertEquals(2, code);
        assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("microphysics.rimingPerSecond"));
        errBytes.reset();
        code = WeatherAppRunner.run(new String[] { "--preset=warmrain", "--set", "microphysics.unknown=1" }, out, err);
        assertEquals(2, code);
        assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("microphysics.unknown"));
    }

    @Test
    public void microphysicsCsvAbsentWhenDisabledAndOldPresetCountsUnchanged() throws Exception {
        Path directory = Files.createTempDirectory("fuzzi-weather-app-micro-disabled");
        try {
            WeatherAppReport smoke = WeatherApp
                .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=20" }));
            assertFalse(smoke.grid().microphysicsEnabled);
            assertEquals(
                7,
                FORMATTER.writeFiles(smoke, WeatherAppOptions.OutputFormat.ALL, directory.toString())
                    .size());
            assertFalse(Files.exists(directory.resolve("microphysics.csv")));
            String smokeText = FORMATTER.toText(smoke);
            assertTrue(smokeText.contains("microphysics (disabled):"));
            assertTrue(smokeText.contains("status=disabled (legacy path) enabled=false"));
            assertFalse(smokeText.contains("NaN"));
            assertFalse(smokeText.contains("Infinity"));

            deleteDirectoryContents(directory);
            WeatherAppReport grid = WeatherApp
                .buildReport(WeatherAppOptions.parse(new String[] { "--preset=grid", "--duration=20" }));
            assertFalse(grid.grid().microphysicsEnabled);
            assertEquals(
                10,
                FORMATTER.writeFiles(grid, WeatherAppOptions.OutputFormat.ALL, directory.toString())
                    .size());
            assertFalse(Files.exists(directory.resolve("microphysics.csv")));
            String gridText = FORMATTER.toText(grid);
            assertTrue(gridText.contains("microphysics (disabled):"));
            assertTrue(gridText.contains("status=disabled (legacy path) enabled=false"));
            assertTrue(gridText.contains("Cloud/moisture microphysics disabled"));

            deleteDirectoryContents(directory);
            WeatherAppReport snow = WeatherApp
                .buildReport(WeatherAppOptions.parse(new String[] { "--preset=snow", "--duration=20" }));
            assertFalse(snow.grid().microphysicsEnabled);
            assertEquals(
                11,
                FORMATTER.writeFiles(snow, WeatherAppOptions.OutputFormat.ALL, directory.toString())
                    .size());
            assertFalse(Files.exists(directory.resolve("microphysics.csv")));

            deleteDirectoryContents(directory);
            WeatherAppReport disabledWarm = WeatherApp.buildReport(
                WeatherAppOptions.parse(
                    new String[] { "--preset=warmrain", "--duration=20", "--set", "microphysics.enabled=false" }));
            assertFalse(disabledWarm.grid().microphysicsEnabled);
            assertEquals(
                11,
                FORMATTER.writeFiles(disabledWarm, WeatherAppOptions.OutputFormat.ALL, directory.toString())
                    .size());
            assertFalse(Files.exists(directory.resolve("microphysics.csv")));
            WeatherAppReport.TimelineSlot slot = disabledWarm.timeline()
                .get(0);
            assertTrue(Double.isNaN(slot.maxRain01));
            assertTrue(Double.isNaN(slot.maxSnow01));
            assertTrue(Double.isNaN(slot.maxGraupel01));
            assertTrue(Double.isNaN(slot.maxReflectivityDbz));
            assertTrue(Double.isNaN(slot.meanPrecipitationEfficiency01));
        } finally {
            deleteRecursive(directory);
        }
    }

    @Test
    public void pausedMicrophysicsPresetReportsUnavailableTimelineAndHonestOutlook() throws Exception {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=warmrain", "--duration=30", "--pause-at=0", "--resume-at=30",
                    "--slot-seconds=30" }));
        assertTrue(report.grid().enabled);
        assertTrue(report.grid().microphysicsEnabled);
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
        assertTrue(Double.isNaN(slot.maxRain01));
        assertTrue(Double.isNaN(slot.maxSnow01));
        assertTrue(Double.isNaN(slot.maxGraupel01));
        assertTrue(Double.isNaN(slot.maxReflectivityDbz));
        assertTrue(Double.isNaN(slot.maxSubCloudEvaporation01));
        assertTrue(Double.isNaN(slot.meanPrecipitationEfficiency01));
        assertTrue(Double.isNaN(slot.minFreezingLevelMeters));
        assertTrue(Double.isNaN(slot.maxFreezingLevelMeters));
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
        assertFalse(outlookJson.contains("NOWCAST"));
        assertFalse(outlookJson.contains("tornado"));
        assertFalse(outlookJson.contains("tornado genesis"));
        assertFalse(outlookJson.contains("path"));
        assertTrue(outlookJson.contains("\"etaSeconds\": null"));
        String text = FORMATTER.toText(report);
        assertTrue(text.contains("never forecast future tornado genesis, tornado paths or tornado ETA"));
        assertTrue(text.contains("No ETA is reported for paused, offscreen or otherwise unavailable storm data."));
        assertTrue(text.contains("Cloud/moisture microphysics proxy enabled"));
        String timelineCsv = FORMATTER.toTimelineCsv(report);
        assertTrue(timelineCsv.contains(",false,0,n/a,n/a,n/a,n/a,n/a,n/a,"));
        assertTrue(timelineCsv.endsWith("n/a\n"));

        Path directory = Files.createTempDirectory("fuzzi-weather-app-micro-paused");
        try {
            List<Path> written = FORMATTER.writeFiles(report, WeatherAppOptions.OutputFormat.ALL, directory.toString());
            assertEquals(12, written.size());
            String microCsv = read(directory.resolve("microphysics.csv"));
            assertTrue(microCsv.startsWith(WeatherAppFormatter.MICROPHYSICS_HEADER + "\n"));
            assertFalse(microCsv.contains("NaN"));
        } finally {
            deleteRecursive(directory);
        }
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

    private static final class WarmRows {

        static String order(WeatherAppEffectiveConfig config) {
            StringBuilder out = new StringBuilder();
            for (WeatherAppEffectiveConfig.Row row : config.rows()) {
                if (row.key()
                    .startsWith("microphysics.")) {
                    out.append(row.key())
                        .append(',');
                }
            }
            return out.toString();
        }
    }

    private static WeatherAppEffectiveConfig.Row row(WeatherAppEffectiveConfig config, String key) {
        for (WeatherAppEffectiveConfig.Row row : config.rows()) {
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

    private static void deleteDirectoryContents(Path directory) throws IOException {
        if (directory == null || !Files.exists(directory)) return;
        try (Stream<Path> entries = Files.list(directory)) {
            List<Path> paths = new java.util.ArrayList<Path>();
            entries.forEach(paths::add);
            for (Path path : paths) deleteRecursive(path);
        }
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
