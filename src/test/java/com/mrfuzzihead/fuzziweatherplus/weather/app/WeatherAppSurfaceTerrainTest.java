package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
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

import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;

public class WeatherAppSurfaceTerrainTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void newSurfaceTerrainPresetsAreEnabledFiniteStableAndWriteElevenFiles() throws Exception {
        WeatherAppPreset[] presets = { WeatherAppPreset.TERRAIN, WeatherAppPreset.LANDSEA, WeatherAppPreset.SNOW,
            WeatherAppPreset.RADIATION };
        for (WeatherAppPreset preset : presets) {
            String[] args = { "--preset=" + preset.flagName(), "--format=all" };
            WeatherAppReport first = WeatherApp.buildReport(WeatherAppOptions.parse(args));
            WeatherAppReport second = WeatherApp.buildReport(WeatherAppOptions.parse(args));
            WeatherAppReport.GridSummary g = first.grid();

            assertTrue(preset.flagName() + " grid enabled", g.enabled);
            assertTrue(preset.flagName() + " grid active", g.active);
            assertEquals(preset.flagName() + " surface flag", preset.surfaceConfig().enabled, g.surfaceEnabled);
            assertEquals(preset.flagName() + " terrain flag", preset.terrainConfig().enabled, g.terrainEnabled);
            assertTrue(preset.flagName() + " should enable surface or terrain", g.surfaceEnabled || g.terrainEnabled);
            assertEquals(16, g.widthCells);
            assertEquals(16, g.heightCells);
            assertEquals(
                8,
                first.gridProfile()
                    .size());
            assertEquals(
                g.widthCells * g.heightCells,
                g.landCellCount + g.waterCellCount + g.iceCellCount + g.vegetationCellCount);

            assertFinite(g.meanSlope01, "meanSlope01");
            assertFinite(g.maxSlope01, "maxSlope01");
            assertFinite(g.meanSurfaceMoisture01, "meanSurfaceMoisture01");
            assertFinite(g.meanRootZoneMoisture01, "meanRootZoneMoisture01");
            assertFinite(g.meanSnowDepthMeters, "meanSnowDepthMeters");
            assertFinite(g.maxSnowDepthMeters, "maxSnowDepthMeters");
            assertFinite(g.meanSnowAlbedo01, "meanSnowAlbedo01");
            assertFinite(g.meanSurfaceAlbedo01, "meanSurfaceAlbedo01");
            assertFinite(g.meanAbsorbedSolarWm2, "meanAbsorbedSolarWm2");
            assertFinite(g.meanLongwaveLossWm2, "meanLongwaveLossWm2");
            assertFinite(g.minNetRadiationWm2, "minNetRadiationWm2");
            assertFinite(g.meanNetRadiationWm2, "meanNetRadiationWm2");
            assertFinite(g.maxNetRadiationWm2, "maxNetRadiationWm2");
            assertFinite(g.meanSensibleHeatFluxWm2, "meanSensibleHeatFluxWm2");
            assertFinite(g.meanLatentHeatFluxWm2, "meanLatentHeatFluxWm2");
            assertFinite(g.maxOrographicLift01, "maxOrographicLift01");
            assertFinite(g.maxRainShadow01, "maxRainShadow01");
            assertFinite(g.maxTerrainBlocking01, "maxTerrainBlocking01");
            assertFinite(g.maxPrecipitationProxy01, "maxPrecipitationProxy01");

            for (WeatherAppReport.GridLevelRow row : first.gridProfile()) {
                assertFinite(row.heightMeters, "height");
                assertFinite(row.temperatureC, "temperature");
                assertFinite(row.dewPointC, "dewPoint");
                assertFinite(row.pressureHpa, "pressure");
                assertFinite(row.humidity, "humidity");
                assertFinite(row.windXMps, "windX");
                assertFinite(row.windZMps, "windZ");
                assertFinite(row.cloud01, "cloud");
                assertFinite(row.elevationMeters, "elevation");
                assertNotNull(row.surfaceType);
                assertFinite(row.slope01, "slope");
                assertFinite(row.vegetation01, "vegetation");
                assertFinite(row.surfaceMoisture01, "surfaceMoisture");
                assertFinite(row.rootZoneMoisture01, "rootZoneMoisture");
                assertFinite(row.snowDepthMeters, "snowDepth");
                assertFinite(row.snowAlbedo01, "snowAlbedo");
                assertFinite(row.surfaceAlbedo01, "surfaceAlbedo");
                assertFinite(row.absorbedSolarWm2, "absorbedSolar");
                assertFinite(row.longwaveLossWm2, "longwaveLoss");
                assertFinite(row.netRadiationWm2, "netRadiation");
                assertFinite(row.sensibleHeatFluxWm2, "sensible");
                assertFinite(row.latentHeatFluxWm2, "latent");
                assertFinite(row.orographicLift01, "orographicLift");
                assertFinite(row.rainShadow01, "rainShadow");
                assertFinite(row.terrainBlocking01, "terrainBlocking");
                assertFinite(row.precipitationProxy01, "precipitationProxy");
            }

            assertEquals(
                1,
                first.timeline()
                    .size());
            WeatherAppReport.TimelineSlot slot = first.timeline()
                .get(0);
            assertEquals(300, slot.sampleCount);
            if (g.surfaceEnabled) {
                assertFinite(slot.minNetRadiationWm2, "timeline minNetRadiation");
                assertFinite(slot.maxNetRadiationWm2, "timeline maxNetRadiation");
                assertFinite(slot.maxSnowDepthMeters, "timeline maxSnowDepth");
                assertTrue(slot.minNetRadiationWm2 <= slot.maxNetRadiationWm2);
            } else {
                assertTrue(Double.isNaN(slot.minNetRadiationWm2));
                assertTrue(Double.isNaN(slot.maxSnowDepthMeters));
            }
            if (g.terrainEnabled) {
                assertFinite(slot.maxOrographicLift01, "timeline maxOrographic");
                assertFinite(slot.maxRainShadow01, "timeline maxRainShadow");
                assertFinite(slot.maxTerrainBlocking01, "timeline maxTerrainBlocking");
                assertFinite(slot.maxPrecipitationProxy01, "timeline maxPrecipitationProxy");
            } else {
                assertTrue(Double.isNaN(slot.maxOrographicLift01));
                assertTrue(Double.isNaN(slot.maxRainShadow01));
            }

            String text = FORMATTER.toText(first);
            String json = FORMATTER.toJson(first);
            assertTrue(text.contains("schemaVersion: m6.3b-weather-app-1"));
            assertTrue(json.contains("\"schemaVersion\": \"m6.3b-weather-app-1\""));
            assertTrue(text.contains("surface (" + (g.surfaceEnabled ? "enabled" : "disabled") + "):"));
            assertTrue(text.contains("terrain (" + (g.terrainEnabled ? "enabled" : "disabled") + "):"));
            assertFalse(text.contains("NaN"));
            assertFalse(text.contains("Infinity"));
            assertFalse(json.contains("NaN"));
            assertFalse(json.contains("Infinity"));
            assertTrue(json.contains("\"surface\": {"));
            assertTrue(json.contains("\"terrain\": {"));

            assertEquals(FORMATTER.toText(first), FORMATTER.toText(second));
            assertEquals(FORMATTER.toJson(first), FORMATTER.toJson(second));
            assertEquals(FORMATTER.toEffectiveConfigCsv(first), FORMATTER.toEffectiveConfigCsv(second));
            assertEquals(FORMATTER.toTimelineCsv(first), FORMATTER.toTimelineCsv(second));
            assertEquals(FORMATTER.toWindProfileCsv(first), FORMATTER.toWindProfileCsv(second));
            assertEquals(FORMATTER.toTracksCsv(first), FORMATTER.toTracksCsv(second));
            assertEquals(FORMATTER.toAtmosphereCsv(first), FORMATTER.toAtmosphereCsv(second));
            assertEquals(FORMATTER.toGridProfileCsv(first), FORMATTER.toGridProfileCsv(second));
            assertEquals(FORMATTER.toStormFeedbackCsv(first), FORMATTER.toStormFeedbackCsv(second));
            assertEquals(FORMATTER.toSurfaceCsv(first), FORMATTER.toSurfaceCsv(second));

            Path directory = Files.createTempDirectory("fuzzi-weather-app-surface-" + preset.flagName());
            try {
                List<Path> written = FORMATTER
                    .writeFiles(first, WeatherAppOptions.OutputFormat.ALL, directory.toString());
                assertEquals(11, written.size());
                for (String name : new String[] { "report.txt", "weather-report.txt", "report.json",
                    "effective-config.csv", "timeline.csv", "wind-profile.csv", "tracks.csv", "atmosphere.csv",
                    "grid-profile.csv", "storm-feedback.csv", "surface.csv" }) {
                    assertTrue("missing " + name, Files.exists(directory.resolve(name)));
                }
                String surface = read(directory.resolve("surface.csv"));
                assertTrue(surface.startsWith(WeatherAppFormatter.SURFACE_HEADER + "\n"));
                assertEquals(
                    2,
                    surface.trim()
                        .split("\n").length);
                assertFalse(surface.contains("NaN"));
                String gridProfile = read(directory.resolve("grid-profile.csv"));
                assertTrue(gridProfile.startsWith(WeatherAppFormatter.GRID_PROFILE_HEADER + "\n"));
                assertEquals(9, gridProfile.split("\n").length);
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
    public void terrainPresetShowsOrographyAndDiffersWhenTerrainDisabled() {
        WeatherAppReport terrain = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=terrain" }));
        WeatherAppReport flat = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=terrain", "--set", "terrain.enabled=false" }));

        assertTrue(terrain.grid().terrainEnabled);
        assertFalse(terrain.grid().surfaceEnabled);
        assertTrue("maxOrographic=" + terrain.grid().maxOrographicLift01, terrain.grid().maxOrographicLift01 > 0.0D);
        assertTrue("maxRainShadow=" + terrain.grid().maxRainShadow01, terrain.grid().maxRainShadow01 > 0.0D);
        assertTrue(
            "maxTerrainBlocking=" + terrain.grid().maxTerrainBlocking01,
            terrain.grid().maxTerrainBlocking01 > 0.0D);
        assertTrue(
            "maxPrecipitationProxy=" + terrain.grid().maxPrecipitationProxy01,
            terrain.grid().maxPrecipitationProxy01 > 0.0D);
        assertTrue("slope should be positive", terrain.grid().maxSlope01 > 0.0D);
        WeatherAppReport.GridLevelRow obs = terrain.gridProfile()
            .get(0);
        assertTrue("observer ridge elevation=" + obs.elevationMeters, obs.elevationMeters > 0.0D);
        assertTrue("observer orographic lift", obs.orographicLift01 > 0.0D);
        assertFinite(obs.precipitationProxy01, "precip proxy");

        assertFalse(flat.grid().terrainEnabled);
        assertEquals(0.0D, flat.grid().maxOrographicLift01, 0.0D);
        assertEquals(0.0D, flat.grid().maxRainShadow01, 0.0D);
        assertEquals(0.0D, flat.grid().maxTerrainBlocking01, 0.0D);
        for (WeatherAppReport.GridLevelRow row : flat.gridProfile()) {
            assertEquals(0.0D, row.orographicLift01, 0.0D);
            assertEquals(0.0D, row.rainShadow01, 0.0D);
            assertEquals(0.0D, row.terrainBlocking01, 0.0D);
        }
        assertTrue(
            "terrain should increase cloud: on=" + terrain.grid().maxCloud01 + " off=" + flat.grid().maxCloud01,
            terrain.grid().maxCloud01 > flat.grid().maxCloud01);
        assertTrue(
            "terrain should increase precipitation proxy: on=" + terrain.grid().maxPrecipitationProxy01
                + " off="
                + flat.grid().maxPrecipitationProxy01,
            terrain.grid().maxPrecipitationProxy01 > flat.grid().maxPrecipitationProxy01);
        assertNotEquals(terrain.grid().meanHumidity, flat.grid().meanHumidity, 1.0E-9D);
        assertTrue(terrain.grid().meanHumidity < flat.grid().meanHumidity);
        assertTrue(
            FORMATTER.toText(flat)
                .contains("Terrain/orography proxy disabled"));
        assertFalse(
            FORMATTER.toJson(terrain)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(flat)
                .contains("NaN"));
    }

    @Test
    public void landSeaPresetShowsCoastTypesTemperatureAndHeatCapacityResponse() {
        WeatherAppReport water = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=landsea", "--position=-300,0" }));
        WeatherAppReport land = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=landsea", "--position=300,0" }));
        WeatherAppReport waterLowHeatCapacity = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=landsea", "--position=-300,0", "--set",
                    "surface.waterHeatCapacityFactor=1" }));

        assertTrue(water.grid().surfaceEnabled);
        assertFalse(water.grid().terrainEnabled);
        assertTrue("water cells > 0", water.grid().waterCellCount > 0);
        assertTrue("land/vegetation cells > 0", water.grid().vegetationCellCount + water.grid().landCellCount > 0);
        assertTrue(
            "water observer type WATER",
            water.gridProfile()
                .get(0).surfaceType.equals("WATER"));
        assertTrue(
            "land observer type VEGETATION/LAND",
            land.gridProfile()
                .get(0).surfaceType.equals("VEGETATION")
                || land.gridProfile()
                    .get(0).surfaceType.equals("LAND"));
        assertEquals(
            64.0D,
            water.gridProfile()
                .get(0).elevationMeters,
            1.0E-9D);
        assertEquals(
            64.0D,
            land.gridProfile()
                .get(0).elevationMeters,
            1.0E-9D);

        assertTrue(
            "land should warm faster than water: land=" + land.current().temperatureCelsius
                + " water="
                + water.current().temperatureCelsius,
            land.current().temperatureCelsius > water.current().temperatureCelsius + 0.05D);
        assertTrue(
            "water absorbs more solar at the observer: water=" + water.gridProfile()
                .get(0).absorbedSolarWm2
                + " land="
                + land.gridProfile()
                    .get(0).absorbedSolarWm2,
            water.gridProfile()
                .get(0).absorbedSolarWm2
                > land.gridProfile()
                    .get(0).absorbedSolarWm2);
        assertTrue(
            "lower water heat capacity should warm water faster: lowHC="
                + waterLowHeatCapacity.current().temperatureCelsius
                + " water="
                + water.current().temperatureCelsius,
            waterLowHeatCapacity.current().temperatureCelsius > water.current().temperatureCelsius + 0.2D);
        assertNotEquals(land.current().windSpeedMps, water.current().windSpeedMps, 1.0E-4D);
        assertFinite(water.grid().meanAbsorbedSolarWm2, "water absorbed solar");
        assertFinite(water.grid().meanNetRadiationWm2, "water net radiation");
        assertFinite(land.grid().meanSensibleHeatFluxWm2, "land sensible");
        assertFinite(land.grid().meanLatentHeatFluxWm2, "land latent");
        assertFalse(
            FORMATTER.toJson(water)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(land)
                .contains("NaN"));
    }

    @Test
    public void radiationPresetShowsEnergyBalanceAndCloudRadiationOverrides() {
        WeatherAppReport cloudy = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=radiation" }));
        WeatherAppReport clear = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=radiation", "--set", "surface.cloudShadingFraction=0", "--set",
                    "surface.cloudLongwaveReduction=0" }));

        assertTrue(cloudy.grid().surfaceEnabled);
        assertFalse(cloudy.grid().terrainEnabled);
        assertTrue(
            "meanAbsorbedSolarWm2=" + cloudy.grid().meanAbsorbedSolarWm2,
            cloudy.grid().meanAbsorbedSolarWm2 > 0.0D);
        assertTrue(
            "meanLongwaveLossWm2=" + cloudy.grid().meanLongwaveLossWm2,
            cloudy.grid().meanLongwaveLossWm2 > 0.0D);
        assertFinite(cloudy.grid().minNetRadiationWm2, "min net");
        assertFinite(cloudy.grid().meanNetRadiationWm2, "mean net");
        assertFinite(cloudy.grid().maxNetRadiationWm2, "max net");
        assertTrue(cloudy.grid().minNetRadiationWm2 <= cloudy.grid().meanNetRadiationWm2);
        assertTrue(cloudy.grid().meanNetRadiationWm2 <= cloudy.grid().maxNetRadiationWm2);
        assertFinite(cloudy.grid().meanSensibleHeatFluxWm2, "sensible");
        assertFinite(cloudy.grid().meanLatentHeatFluxWm2, "latent");
        assertTrue("maxCloud01=" + cloudy.grid().maxCloud01, cloudy.grid().maxCloud01 > 0.0D);
        assertTrue("meanCloud01=" + cloudy.grid().meanCloud01, cloudy.grid().meanCloud01 > 0.0D);
        assertTrue(
            "observer cloud=" + cloudy.gridProfile()
                .get(0).cloud01,
            cloudy.gridProfile()
                .get(0).cloud01 > 0.0D);
        assertTrue(
            cloudy.gridProfile()
                .get(0).absorbedSolarWm2 > 0.0D);
        assertTrue(
            cloudy.gridProfile()
                .get(0).longwaveLossWm2 > 0.0D);

        WeatherAppReport.TimelineSlot slot = cloudy.timeline()
            .get(0);
        assertFinite(slot.minNetRadiationWm2, "timeline net min");
        assertFinite(slot.maxNetRadiationWm2, "timeline net max");
        assertTrue(slot.minNetRadiationWm2 <= slot.maxNetRadiationWm2);

        assertTrue(clear.grid().maxCloud01 > 0.0D);
        assertTrue(
            "cloud shading should reduce absorbed solar: cloudy=" + cloudy.grid().meanAbsorbedSolarWm2
                + " clear="
                + clear.grid().meanAbsorbedSolarWm2,
            cloudy.grid().meanAbsorbedSolarWm2 < clear.grid().meanAbsorbedSolarWm2);
        assertTrue(
            "cloud longwave reduction should reduce longwave loss: cloudy=" + cloudy.grid().meanLongwaveLossWm2
                + " clear="
                + clear.grid().meanLongwaveLossWm2,
            cloudy.grid().meanLongwaveLossWm2 < clear.grid().meanLongwaveLossWm2);
        assertTrue(cloudy.grid().meanNetRadiationWm2 < clear.grid().meanNetRadiationWm2);
        assertTrue(clear.grid().surfaceEnabled);
        assertFalse(
            FORMATTER.toJson(cloudy)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(clear)
                .contains("NaN"));
    }

    @Test
    public void snowPresetAccumulatesBoundedSnowRaisesAlbedoAndDiffersWhenDisabledOrGainZero() {
        WeatherAppReport snow = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=snow" }));
        WeatherAppReport gainZero = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=snow", "--set", "surface.snowGainMetersPerSecond=0" }));
        WeatherAppReport surfaceOff = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=snow", "--set", "surface.enabled=false" }));

        assertTrue(snow.grid().surfaceEnabled);
        assertFalse(snow.grid().terrainEnabled);
        assertTrue("maxSnowDepth=" + snow.grid().maxSnowDepthMeters, snow.grid().maxSnowDepthMeters > 0.25D);
        assertTrue(snow.grid().meanSnowDepthMeters > 0.0D);
        assertTrue(
            "snow depth bounded",
            snow.grid().maxSnowDepthMeters <= 2.0D && snow.grid().maxSnowDepthMeters >= 0.0D);
        assertTrue(
            "meanSnowAlbedo should exceed bare land: " + snow.grid().meanSnowAlbedo01,
            snow.grid().meanSnowAlbedo01 > 0.55D && snow.grid().meanSnowAlbedo01 > SurfaceType.LAND.baseAlbedo);
        assertTrue(
            "meanSurfaceAlbedo should rise with snow: " + snow.grid().meanSurfaceAlbedo01,
            snow.grid().meanSurfaceAlbedo01 > 0.25D && snow.grid().meanSurfaceAlbedo01 > SurfaceType.LAND.baseAlbedo);
        WeatherAppReport.GridLevelRow snowObserver = snow.gridProfile()
            .get(0);
        assertTrue("observer snow depth=" + snowObserver.snowDepthMeters, snowObserver.snowDepthMeters > 0.1D);
        assertTrue("observer surface albedo=" + snowObserver.surfaceAlbedo01, snowObserver.surfaceAlbedo01 > 0.55D);
        assertTrue(snowObserver.netRadiationWm2 != snowObserver.absorbedSolarWm2);

        assertTrue(gainZero.grid().surfaceEnabled);
        assertTrue(
            "snow gain should raise max snow depth: full=" + snow.grid().maxSnowDepthMeters
                + " gainZero="
                + gainZero.grid().maxSnowDepthMeters,
            snow.grid().maxSnowDepthMeters > gainZero.grid().maxSnowDepthMeters + 0.05D);
        assertTrue(snow.grid().meanSurfaceAlbedo01 > gainZero.grid().meanSurfaceAlbedo01);
        assertTrue(
            "snow albedo feedback should reduce absorbed solar: full=" + snow.grid().meanAbsorbedSolarWm2
                + " gainZero="
                + gainZero.grid().meanAbsorbedSolarWm2,
            snow.grid().meanAbsorbedSolarWm2 < gainZero.grid().meanAbsorbedSolarWm2);
        assertTrue(snow.grid().meanNetRadiationWm2 < gainZero.grid().meanNetRadiationWm2);
        assertTrue(
            snowObserver.snowDepthMeters > gainZero.gridProfile()
                .get(0).snowDepthMeters);
        assertTrue(
            snowObserver.surfaceAlbedo01 > gainZero.gridProfile()
                .get(0).surfaceAlbedo01);

        assertFalse(surfaceOff.grid().surfaceEnabled);
        assertEquals(0.0D, surfaceOff.grid().meanAbsorbedSolarWm2, 0.0D);
        assertEquals(0.0D, surfaceOff.grid().meanLongwaveLossWm2, 0.0D);
        assertTrue(snow.grid().maxSnowDepthMeters > surfaceOff.grid().maxSnowDepthMeters);
        assertTrue(
            snowObserver.surfaceAlbedo01 > surfaceOff.gridProfile()
                .get(0).surfaceAlbedo01);
        assertTrue(snow.grid().meanTemperatureC > surfaceOff.grid().meanTemperatureC);
        assertFalse(
            FORMATTER.toJson(snow)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(gainZero)
                .contains("NaN"));
        assertFalse(
            FORMATTER.toJson(surfaceOff)
                .contains("NaN"));
    }

    @Test
    public void surfaceTerrainOverridesProvenanceCanonicalizationAndValidation() throws Exception {
        WeatherAppOptions options = WeatherAppOptions.parse(
            new String[] { "--preset=baseline", "--set", "surface.enabled=true", "--set",
                "surface.latitudeDegrees=-45.0", "--set", "surface.solarConstantWm2=1500", "--set",
                "surface.waterHeatCapacityFactor=2", "--set", "surface.snowGainMetersPerSecond=0.0100", "--set",
                "terrain.enabled=true", "--set", "terrain.orographicLiftGain=2", "--set",
                "terrain.maxElevationMeters=2048" });
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(
            options.presetDefinition(),
            options.overrides());
        assertEquals("true", effective.effectiveValue("surface.enabled"));
        assertEquals("-45", effective.effectiveValue("surface.latitudeDegrees"));
        assertEquals("2", effective.effectiveValue("surface.waterHeatCapacityFactor"));
        assertEquals("0.01", effective.effectiveValue("surface.snowGainMetersPerSecond"));
        assertEquals("true", effective.effectiveValue("terrain.enabled"));
        assertEquals("2", effective.effectiveValue("terrain.orographicLiftGain"));
        assertEquals("2048", effective.effectiveValue("terrain.maxElevationMeters"));
        assertTrue(effective.surfaceConfig().enabled);
        assertEquals(-45.0D, effective.surfaceConfig().latitudeDegrees, 0.0D);
        assertEquals(1500.0D, effective.surfaceConfig().solarConstantWm2, 0.0D);
        assertEquals(2.0D, effective.surfaceConfig().waterHeatCapacityFactor, 0.0D);
        assertEquals(0.01D, effective.surfaceConfig().snowGainMetersPerSecond, 0.0D);
        assertTrue(effective.terrainConfig().enabled);
        assertEquals(2.0D, effective.terrainConfig().orographicLiftGain, 0.0D);
        assertEquals(2048.0D, effective.terrainConfig().maxElevationMeters, 0.0D);

        WeatherAppEffectiveConfig.Row latRow = row(effective, "surface.latitudeDegrees");
        assertEquals("override", latRow.source());
        assertEquals("35", latRow.defaultValue());
        assertEquals("35", latRow.presetValue());
        assertEquals("[-90, 90]", latRow.range());
        WeatherAppEffectiveConfig.Row terrainEnabledRow = row(effective, "terrain.enabled");
        assertEquals("override", terrainEnabledRow.source());
        assertEquals("false", terrainEnabledRow.defaultValue());
        assertEquals("false", terrainEnabledRow.presetValue());

        int surfaceKeys = 0;
        int terrainKeys = 0;
        for (String key : WeatherAppKnobOverrides.knobs()
            .keySet()) {
            assertNotNull(row(effective, key));
            if (key.startsWith("surface.")) surfaceKeys++;
            if (key.startsWith("terrain.")) terrainKeys++;
        }
        assertEquals(26, surfaceKeys);
        assertEquals(9, terrainKeys);
        assertEquals("[100, 8192]", row(effective, "terrain.maxElevationMeters").range());
        assertEquals("[0, 0.01]", row(effective, "surface.snowGainMetersPerSecond").range());
        assertEquals("0.0002", row(effective, "surface.snowGainMetersPerSecond").defaultValue());

        WeatherAppEffectiveConfig terrainPreset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.TERRAIN,
            Collections.<String, String>emptyMap());
        assertEquals("preset", row(terrainPreset, "terrain.enabled").source());
        assertEquals("true", row(terrainPreset, "terrain.enabled").effectiveValue());
        assertEquals("false", row(terrainPreset, "terrain.enabled").defaultValue());
        assertEquals("1.5", row(terrainPreset, "terrain.orographicLiftGain").effectiveValue());
        assertEquals("1", row(terrainPreset, "terrain.orographicLiftGain").defaultValue());
        assertEquals("default", row(terrainPreset, "surface.enabled").source());
        WeatherAppEffectiveConfig landSeaPreset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.LANDSEA,
            Collections.<String, String>emptyMap());
        assertEquals("preset", row(landSeaPreset, "surface.enabled").source());
        assertEquals("0.05", row(landSeaPreset, "surface.thermalResponseCPerHourPerWm2").effectiveValue());
        assertEquals("0.01", row(landSeaPreset, "surface.thermalResponseCPerHourPerWm2").defaultValue());
        WeatherAppEffectiveConfig radiationPreset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.RADIATION,
            Collections.<String, String>emptyMap());
        assertEquals("0.5", row(radiationPreset, "surface.cloudShadingFraction").effectiveValue());
        assertEquals("0.45", row(radiationPreset, "surface.cloudShadingFraction").defaultValue());
        assertEquals("0.4", row(radiationPreset, "surface.cloudLongwaveReduction").effectiveValue());
        assertEquals("0.35", row(radiationPreset, "surface.cloudLongwaveReduction").defaultValue());
        WeatherAppEffectiveConfig snowPreset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.SNOW,
            Collections.<String, String>emptyMap());
        assertEquals("0.01", row(snowPreset, "surface.snowGainMetersPerSecond").effectiveValue());
        assertEquals("0.0002", row(snowPreset, "surface.snowGainMetersPerSecond").defaultValue());

        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=baseline", "--duration=5", "--set", "grid.enabled=true", "--set",
                    "surface.enabled=true", "--set", "terrain.enabled=true" }));
        assertTrue(report.grid().surfaceEnabled);
        assertTrue(report.grid().terrainEnabled);
        assertTrue(
            report.gridProfile()
                .size() == 8);
        assertFalse(
            FORMATTER.toJson(report)
                .contains("NaN"));

        String[] invalid = { "surface.unknown=1", "terrain.unknown=1", "surface.latitudeDegrees=91",
            "surface.latitudeDegrees=-91", "surface.thermalResponseCPerHourPerWm2=0.2",
            "surface.waterHeatCapacityFactor=0.1", "surface.snowGainMetersPerSecond=0.02", "surface.enabled=maybe",
            "surface.cloudShadingFraction=1.5", "surface.latentFraction=-0.1", "surface.snowFullDepthMeters=0.001",
            "terrain.orographicLiftGain=3.5", "terrain.blockingStrength=-0.1", "terrain.maxElevationMeters=50",
            "terrain.orographicWindScaleMps=0", "terrain.enabled=yes", "terrain.elevationLapseKPerMeter=0.03" };
        for (String setting : invalid) {
            expectIllegal(new String[] { "--set", setting });
        }
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBytes, true, "UTF-8");
        PrintStream err = new PrintStream(errBytes, true, "UTF-8");
        int code = WeatherAppRunner.run(new String[] { "--set", "surface.latitudeDegrees=100" }, out, err);
        assertEquals(2, code);
        assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("surface.latitudeDegrees"));
        errBytes.reset();
        code = WeatherAppRunner.run(new String[] { "--set", "terrain.orographicLiftGain=9" }, out, err);
        assertEquals(2, code);
        assertTrue(new String(errBytes.toByteArray(), StandardCharsets.UTF_8).contains("terrain.orographicLiftGain"));
    }

    @Test
    public void surfaceCsvIsAbsentForDisabledPresetsAndDisabledSectionsAreHonest() throws Exception {
        WeatherAppReport smoke = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=20" }));
        WeatherAppReport grid = WeatherApp.buildReport(WeatherAppOptions.parse(new String[] { "--preset=grid" }));
        WeatherAppReport landSea = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=landsea", "--duration=30" }));
        assertFalse(smoke.grid().surfaceEnabled);
        assertFalse(smoke.grid().terrainEnabled);
        assertFalse(grid.grid().surfaceEnabled);
        assertFalse(grid.grid().terrainEnabled);
        assertEquals(0, smoke.grid().landCellCount);
        assertTrue(Double.isNaN(smoke.grid().meanAbsorbedSolarWm2));
        assertTrue(Double.isNaN(smoke.grid().maxOrographicLift01));
        String smokeText = FORMATTER.toText(smoke);
        assertTrue(smokeText.contains("surface (disabled):"));
        assertTrue(smokeText.contains("terrain (disabled):"));
        assertTrue(smokeText.contains("status=disabled (legacy path) enabled=false"));
        String gridText = FORMATTER.toText(grid);
        assertTrue(gridText.contains("Surface radiation/snow proxy disabled"));
        assertTrue(gridText.contains("Terrain/orography proxy disabled"));
        String smokeJson = FORMATTER.toJson(smoke);
        assertTrue(smokeJson.contains("\"surface\": {"));
        assertTrue(smokeJson.contains("\"terrain\": {"));
        assertTrue(smokeJson.contains("\"enabled\": false"));
        assertFalse(smokeText.contains("NaN"));
        assertFalse(smokeJson.contains("NaN"));
        assertFalse(smokeJson.contains("Infinity"));

        int gridIndex = smokeJson.indexOf("\"grid\": {");
        int surfaceIndex = smokeJson.indexOf("\"surface\": {");
        int terrainIndex = smokeJson.indexOf("\"terrain\": {");
        int outlookIndex = smokeJson.indexOf("\"outlook\": [");
        int notesIndex = smokeJson.indexOf("\"notes\": [");
        assertTrue(gridIndex > 0 && surfaceIndex > gridIndex && terrainIndex > surfaceIndex);
        assertTrue(outlookIndex > terrainIndex && notesIndex > outlookIndex);

        Path smokeDir = Files.createTempDirectory("fuzzi-weather-app-no-surface-smoke");
        Path gridDir = Files.createTempDirectory("fuzzi-weather-app-no-surface-grid");
        try {
            List<Path> smokeFiles = FORMATTER
                .writeFiles(smoke, WeatherAppOptions.OutputFormat.ALL, smokeDir.toString());
            assertEquals(7, smokeFiles.size());
            assertFalse(Files.exists(smokeDir.resolve("surface.csv")));
            List<Path> gridFiles = FORMATTER.writeFiles(grid, WeatherAppOptions.OutputFormat.ALL, gridDir.toString());
            assertEquals(10, gridFiles.size());
            assertFalse(Files.exists(gridDir.resolve("surface.csv")));
            assertEquals(0.0D, grid.grid().meanAbsorbedSolarWm2, 0.0D);
            assertEquals(0.0D, grid.grid().maxOrographicLift01, 0.0D);
        } finally {
            deleteRecursive(smokeDir);
            deleteRecursive(gridDir);
        }
        assertTrue(landSea.grid().surfaceEnabled);
        String landSeaCsv = FORMATTER.toSurfaceCsv(landSea);
        assertTrue(landSeaCsv.startsWith(WeatherAppFormatter.SURFACE_HEADER + "\n"));
        assertTrue(landSeaCsv.split("\n")[1].startsWith("true,false,"));
        assertFalse(landSeaCsv.contains("NaN"));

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

    @Test
    public void pausedSurfaceRunStaysHonestAndFreeOfNonFiniteValues() {
        WeatherAppReport report = WeatherApp.buildReport(
            WeatherAppOptions.parse(
                new String[] { "--preset=radiation", "--duration=30", "--pause-at=0", "--resume-at=30",
                    "--slot-seconds=30" }));
        assertTrue(report.grid().enabled);
        assertTrue(report.grid().surfaceEnabled);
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
        assertTrue(Double.isNaN(slot.minNetRadiationWm2));
        assertTrue(Double.isNaN(slot.maxNetRadiationWm2));
        assertTrue(Double.isNaN(slot.maxSnowDepthMeters));
        assertTrue(Double.isNaN(slot.maxOrographicLift01));
        assertTrue(Double.isNaN(slot.maxRainShadow01));
        assertTrue(Double.isNaN(slot.maxTerrainBlocking01));
        assertTrue(Double.isNaN(slot.maxPrecipitationProxy01));
        assertFalse(
            report.outlook()
                .isEmpty());
        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            assertEquals("OUTLOOK", row.basis);
            assertFalse(row.simulated);
            assertTrue(Double.isNaN(row.etaSeconds));
        }
        String json = FORMATTER.toJson(report);
        String text = FORMATTER.toText(report);
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));
        assertFalse(text.contains("NaN"));
        assertFalse(text.contains("Infinity"));
        int outlookStart = json.indexOf("\"outlook\": [");
        int notesStart = json.indexOf("\"notes\": [");
        assertTrue(outlookStart > 0 && notesStart > outlookStart);
        String outlookJson = json.substring(outlookStart, notesStart);
        assertFalse(outlookJson.contains("tornado"));
        assertFalse(outlookJson.contains("tornado genesis"));
        assertFalse(outlookJson.contains("path"));
        assertFalse(outlookJson.contains("NOWCAST"));
        assertTrue(outlookJson.contains("\"etaSeconds\": null"));
        assertTrue(json.contains("No ETA is reported for paused, offscreen or otherwise unavailable storm data."));
        assertTrue(json.contains("never forecast future tornado genesis, tornado paths or tornado ETA"));
        String timelineCsv = FORMATTER.toTimelineCsv(report);
        assertTrue(timelineCsv.contains(",false,0,n/a,n/a,n/a,n/a,n/a,n/a,"));
        assertTrue(timelineCsv.contains(",false,n/a,n/a,n/a,n/a,n/a,n/a,"));
        assertFalse(timelineCsv.contains("NaN"));
        String surfaceCsv = FORMATTER.toSurfaceCsv(report);
        assertTrue(surfaceCsv.startsWith(WeatherAppFormatter.SURFACE_HEADER + "\n"));
        assertFalse(surfaceCsv.contains("NaN"));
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
