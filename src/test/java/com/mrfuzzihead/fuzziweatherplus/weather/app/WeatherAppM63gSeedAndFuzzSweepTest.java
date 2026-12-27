package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

/**
 * M6.3g deterministic seed-corpus and property/fuzz sweeps over environmental parameter combinations. Uses a fixed
 * local pseudo-random driver (no wall clock or unseeded randomness) and checks finite/bounded/deterministic outputs,
 * not calibrated real-world skill.
 */
public class WeatherAppM63gSeedAndFuzzSweepTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    private static final long[] SEED_CORPUS = { Long.MIN_VALUE, -9223372036854775783L, -1L, 0L, 1L, 2L, 7L, 42L, 1337L,
        987654321L, 1234567890123456789L, Long.MAX_VALUE };

    @Test
    public void seedCorpusSweepIsFiniteDeterministicAndSensitiveToNearbySeeds() {
        List<String> outputs = new ArrayList<String>();
        for (long seed : SEED_CORPUS) {
            String[] args = new String[] { "--preset=climatology", "--duration=20", "--timeline=hourly",
                "--slot-seconds=10", "--seed=" + seed, "--set", "storm.autoSpawn=true", "--set",
                "storm.initialSpawnDelaySeconds=0", "--set", "climatology.enabled=true", "--set",
                "fidelity.enabled=true", "--set", "microphysics.fidelityEnabled=true", "--format=all" };
            WeatherAppReport first = WeatherApp.buildReport(WeatherAppOptions.parse(args));
            WeatherAppReport second = WeatherApp.buildReport(WeatherAppOptions.parse(args));
            String json = FORMATTER.toJson(first);
            assertEquals(json, FORMATTER.toJson(second));
            assertFiniteReportSurface(first, json);
            assertTrue(
                first.timeline()
                    .size() == 2);
            outputs.add(trajectoryDigest(first));
        }
        Set<String> distinct = new HashSet<String>(outputs);
        assertTrue("seed corpus should exercise multiple distinct deterministic outputs", distinct.size() >= 4);
    }

    @Test
    public void nearbySeedCorpusProducesBoundedNonzeroSpread() {
        Set<String> outputs = new HashSet<String>();
        for (int i = 0; i < 8; i++) {
            long seed = 1000L + i;
            WeatherAppReport report = WeatherApp.buildReport(
                WeatherAppOptions.parse(
                    new String[] { "--preset=climatology", "--duration=30", "--seed=" + seed, "--set",
                        "storm.autoSpawn=true", "--set", "storm.initialSpawnDelaySeconds=0", "--set",
                        "climatology.enabled=true", "--set", "regimes.enabled=true", "--set", "ocean.enabled=true",
                        "--set", "hydrology.enabled=true", "--set", "grid.enabled=true", "--set", "grid.widthCells=8",
                        "--set", "grid.heightCells=8", "--set", "surface.enabled=true", "--set", "terrain.enabled=true",
                        "--set", "microphysics.enabled=true", "--set", "conservation.enabled=true", "--set",
                        "synoptic.enabled=true", "--set", "resolved.enabled=true" }));
            String json = FORMATTER.toJson(report);
            assertFiniteReportSurface(report, json);
            outputs.add(trajectoryDigest(report));
        }
        assertTrue("nearby seeds should not all collapse to one identical trajectory", outputs.size() >= 2);
    }

    /** Seed-independent trajectory digest: excludes scenario metadata/seed while covering weather evolution. */
    private static String trajectoryDigest(WeatherAppReport report) {
        return FORMATTER.toTimelineCsv(report) + FORMATTER.toTracksCsv(report) + FORMATTER.toClimatologyCsv(report);
    }

    @Test
    public void propertyFuzzSweepOverEnvironmentalCombinationsStaysFiniteAndBounded() {
        Random random = new Random(0x6336L);
        Set<String> distinct = new HashSet<String>();
        for (int iteration = 0; iteration < 24; iteration++) {
            Map<String, String> overrides = new HashMap<String, String>();
            overrides.put("grid.enabled", "true");
            overrides.put("grid.widthCells", String.valueOf(8 + random.nextInt(9)));
            overrides.put("grid.heightCells", String.valueOf(8 + random.nextInt(9)));
            overrides.put("grid.updateIntervalSeconds", String.valueOf(5 + random.nextInt(11)));
            overrides.put("grid.moistureRelaxSeconds", String.valueOf(300 + random.nextInt(901)));
            overrides.put("grid.cloudDecaySeconds", String.valueOf(60 + random.nextInt(241)));
            overrides.put("surface.enabled", "true");
            overrides.put("surface.latitudeDegrees", String.valueOf(-65.0D + random.nextDouble() * 130.0D));
            overrides.put("surface.axialTiltDegrees", String.valueOf(random.nextDouble() * 45.0D));
            overrides.put("terrain.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("terrain.orographicLiftGain", String.valueOf(random.nextDouble() * 2.0D));
            overrides.put("microphysics.enabled", "true");
            overrides.put("microphysics.evaporationPerSecond", String.valueOf(random.nextDouble() * 0.05D));
            overrides.put("synoptic.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("conservation.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("resolved.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("fidelity.enabled", "true");
            overrides.put("microphysics.fidelityEnabled", String.valueOf(random.nextBoolean()));
            overrides.put("climatology.enabled", "true");
            overrides.put("climatology.seasonPeriodDays", String.valueOf(14 + random.nextInt(120)));
            overrides.put("regimes.enabled", "true");
            overrides.put("regimes.regimeRelaxationSeconds", String.valueOf(120 + random.nextInt(1800)));
            overrides.put("regimes.naoPeriodDays", String.valueOf(3 + random.nextInt(60)));
            overrides.put("ocean.enabled", "true");
            overrides.put("hydrology.enabled", "true");
            overrides.put("hazard.enabled", "true");
            overrides.put("warning.enabled", "true");
            overrides.put("verification.enabled", "true");
            overrides.put("ensemble.enabled", "true");
            overrides.put("assimilation.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("calibration.enabled", "true");
            overrides.put("predictive.enabled", "true");
            overrides.put("gridsync.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("domains.enabled", String.valueOf(random.nextBoolean()));
            overrides.put("weather.daysPerSeason", String.valueOf(1 + random.nextInt(14)));
            long seed = random.nextLong();
            List<String> args = new ArrayList<String>();
            args.add("--preset=hazards");
            args.add("--duration=8");
            args.add("--seed=" + seed);
            args.add("--set");
            args.add("storm.autoSpawn=true");
            args.add("--set");
            args.add("storm.initialSpawnDelaySeconds=0");
            if (iteration % 3 == 0) {
                args.add("--set");
                args.add("grid.enabled=false");
                overrides.put("grid.enabled", "false");
            }
            for (Map.Entry<String, String> entry : overrides.entrySet()) {
                args.add("--set");
                args.add(entry.getKey() + "=" + entry.getValue());
            }
            WeatherAppReport report = WeatherApp.buildReport(WeatherAppOptions.parse(args.toArray(new String[0])));
            String json = FORMATTER.toJson(report);
            assertFiniteReportSurface(report, json);
            final String output = json;
            if (iteration < 4) {
                WeatherAppReport repeat = WeatherApp.buildReport(WeatherAppOptions.parse(args.toArray(new String[0])));
                assertEquals(output, FORMATTER.toJson(repeat));
            }
            distinct.add(trajectoryDigest(report));
        }
        assertTrue("fuzz sweep should exercise varied bounded outcomes", distinct.size() >= 20);
    }

    private static void assertFiniteReportSurface(WeatherAppReport report, String json) {
        assertFalse(json.contains("NaN"));
        assertFalse(json.contains("Infinity"));
        String text = FORMATTER.toText(report);
        assertTrue(text.startsWith("FUZZIWEATHERPLUS WEATHER APP REPORT\nschemaVersion: m6.3g-weather-app-1\n"));
        WeatherAppReport.GridSummary grid = report.grid();
        if (grid.enabled) {
            for (double value : new double[] { grid.meanTemperatureC, grid.minTemperatureC, grid.maxTemperatureC,
                grid.meanHumidity, grid.meanPressurePerturbHpa, grid.maxCloud01, grid.meanSurfaceMoisture01,
                grid.meanSnowDepthMeters, grid.maxReflectivityDbz }) {
                assertTrue("grid summary must be finite, got " + value, Double.isFinite(value));
            }
            assertTrue(grid.meanHumidity >= 0.0D && grid.meanHumidity <= 2.0D);
            assertTrue(grid.maxCloud01 >= 0.0D && grid.maxCloud01 <= 1.0D + 1.0E-9D);
            assertTrue(grid.meanSurfaceMoisture01 >= 0.0D && grid.meanSurfaceMoisture01 <= 2.0D);
            assertTrue(grid.meanSnowDepthMeters >= 0.0D);
        }
        for (WeatherAppReport.StormRow storm : report.storms()) {
            assertTrue(Double.isFinite(storm.x) && Double.isFinite(storm.z) && Double.isFinite(storm.radiusMeters));
            assertTrue(storm.intensity >= 0.0D && storm.intensity <= 1.0D + 1.0E-9D);
            assertTrue(storm.radiusMeters >= 0.0D);
        }
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            assertTrue(Double.isFinite(slot.minTemperatureCelsius));
            assertTrue(Double.isFinite(slot.maxTemperatureCelsius));
            assertTrue(slot.minTemperatureCelsius <= slot.maxTemperatureCelsius + 1.0E-9D);
            if (slot.gridActive) {
                assertTrue(Double.isFinite(slot.maxCloud01));
                assertTrue(slot.maxCloud01 >= 0.0D && slot.maxCloud01 <= 1.0D + 1.0E-9D);
            }
        }
    }
}
