package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormProfile;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.VerticalWindProfile;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

/** Contract tests for the Minecraft-free weather report core. */
public class WeatherReportTest {

    private static final WeatherReportFormatter FORMATTER = new WeatherReportFormatter();

    private static final String FIXTURE_TEXT = "weather-report\n" + "seed=42\n"
        + "simulatedSeconds=300.000\n"
        + "notes (1):\n"
        + "  - fixed fixture\n"
        + "storms (1):\n"
        + "  id=1 mode=SINGLE_CELL stage=MATURE x=100.000 z=-200.000 velocity=2.500 radius=64.000 intensity=0.750 remainingSeconds=120.000 type=RAIN hail=0.100 active=true\n"
        + "events (1):\n"
        + "  type=SPAWNED timeSeconds=0.000 stormId=1 otherStormId=-1 x=100.000 z=-200.000 detail=spawned\n"
        + "environments (1):\n"
        + "  label=final timeSeconds=300.000 stormCount=1 activeStormCount=1 maxIntensity=0.750 lightningCount=0 eventCount=1\n";

    private static final String FIXTURE_CSV_HEADER = "seed,simulated_seconds,record_type,label,event_type,"
        + "time_seconds,storm_id,other_storm_id,mode,stage,x,z,velocity,radius,intensity,remaining_seconds,"
        + "precipitation_type,hail,active,storm_count,active_storm_count,max_intensity,lightning_count,"
        + "event_count,detail\n";

    @Test
    public void textCsvJsonAreDeterministicForFixedReport() {
        WeatherReport report = fixture();

        assertEquals(FIXTURE_TEXT, FORMATTER.toText(report));
        assertEquals(FIXTURE_TEXT, new WeatherReportFormatter().toText(fixture()));

        String csv = FORMATTER.toCsv(report);
        assertTrue(csv.startsWith(FIXTURE_CSV_HEADER));
        assertEquals(4, csv.split("\n").length);
        assertEquals(csv, new WeatherReportFormatter().toCsv(fixture()));

        String json = FORMATTER.toJson(report);
        assertTrue(json.startsWith("{\n  \"seed\": 42,\n"));
        assertEquals(json, new WeatherReportFormatter().toJson(fixture()));

        assertEquals(FIXTURE_TEXT, FORMATTER.toText(report));
        assertEquals(csv, FORMATTER.toCsv(report));
        assertEquals(json, FORMATTER.toJson(report));
    }

    @Test
    public void csvKeepsStableColumnOrderAndCellCounts() {
        String csv = FORMATTER.toCsv(fixture());
        String[] lines = csv.split("\n", -1);
        String header = lines[0];
        assertEquals(FIXTURE_CSV_HEADER.trim(), header);
        assertEquals(WeatherReportFormatter.CSV_COLUMNS.size(), header.split(",", -1).length);

        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isEmpty()) continue;
            assertEquals("row " + i, WeatherReportFormatter.CSV_COLUMNS.size(), lines[i].split(",", -1).length);
        }

        String[] cells = lines[1].split(",", -1);
        assertEquals("42", cells[0]);
        assertEquals("300.000", cells[1]);
        assertEquals("storm", cells[2]);
        assertEquals("1", cells[6]);
        assertEquals("SINGLE_CELL", cells[8]);
        assertEquals("MATURE", cells[9]);
        assertEquals("100.000", cells[10]);
        assertEquals("true", cells[18]);
    }

    @Test
    public void jsonEscapesQuotesBackslashesControlsAndNonAscii() {
        String tricky = "He said \"stop\"\\then\nline\ttab\r-end \u0001 caf\u00e9";
        WeatherReport report = new WeatherReport(
            7L,
            12.5D,
            Collections.<WeatherReport.StormRow>emptyList(),
            Collections.singletonList(new WeatherReport.EventRow("SPAWNED", 1.0D, 1L, -1L, 2.0D, 3.0D, tricky)),
            Collections.singletonList(new WeatherReport.EnvironmentRow("check,\"1\"", 12.5D, 1, 1, 0.5D, 0L, 1)),
            Collections.singletonList(tricky));

        String json = FORMATTER.toJson(report);
        assertTrue(
            json.contains("\"detail\": \"He said \\\"stop\\\"\\\\then\\nline\\ttab\\r-end \\u0001 caf\\u00e9\""));
        assertTrue(json.contains("\"label\": \"check,\\\"1\\\"\""));
        assertFalse(json.contains("\u0001"));

        String text = FORMATTER.toText(report);
        assertFalse(text.contains("caf\u00e9line"));
        assertTrue(text.contains("caf\u00e9"));

        String csv = FORMATTER.toCsv(report);
        assertTrue(csv.contains("\"He said \"\"stop\"\"\\then"));
        assertTrue(csv.contains("\"check,\"\"1\"\"\""));
    }

    @Test
    public void emptyReportRendersEverySection() {
        WeatherReport report = new WeatherReport(
            0L,
            0.0D,
            Collections.<WeatherReport.StormRow>emptyList(),
            Collections.<WeatherReport.EventRow>emptyList(),
            Collections.<WeatherReport.EnvironmentRow>emptyList(),
            Collections.<String>emptyList());

        String text = FORMATTER.toText(report);
        assertTrue(text.contains("notes (0):"));
        assertTrue(text.contains("storms (0):"));
        assertTrue(text.contains("events (0):"));
        assertTrue(text.contains("environments (0):"));

        String csv = FORMATTER.toCsv(report);
        assertEquals(FIXTURE_CSV_HEADER, csv);

        String json = FORMATTER.toJson(report);
        assertTrue(json.contains("\"storms\": [],"));
        assertTrue(json.contains("\"events\": [],"));
        assertTrue(json.contains("\"environments\": [],"));
        assertTrue(json.contains("\"notes\": []"));
    }

    @Test
    public void formatterNeverEmitsNaNOrInfinity() {
        WeatherReport report = new WeatherReport(
            1L,
            Double.NaN,
            Collections.singletonList(
                new WeatherReport.StormRow(
                    1L,
                    "SUPERCELL",
                    "FORMING",
                    Double.NaN,
                    Double.POSITIVE_INFINITY,
                    Double.NEGATIVE_INFINITY,
                    Double.NaN,
                    Double.POSITIVE_INFINITY,
                    Double.NEGATIVE_INFINITY,
                    "RAIN",
                    Double.NaN,
                    true)),
            Collections.singletonList(
                new WeatherReport.EventRow(
                    "MERGED",
                    Double.POSITIVE_INFINITY,
                    1L,
                    2L,
                    Double.NaN,
                    Double.NEGATIVE_INFINITY,
                    "bad numbers")),
            Collections.singletonList(
                new WeatherReport.EnvironmentRow("bad", Double.NaN, 1, 1, Double.POSITIVE_INFINITY, 0L, 1)),
            Collections.singletonList("non-finite fixture"),
            Collections.singletonList(
                new WeatherReport.TornadoRow(
                    4L,
                    1L,
                    Double.NaN,
                    Double.POSITIVE_INFINITY,
                    "NASCENT",
                    Double.NaN,
                    Double.NEGATIVE_INFINITY,
                    Double.POSITIVE_INFINITY,
                    Double.NaN,
                    Double.POSITIVE_INFINITY,
                    Double.NaN,
                    "EFU",
                    Double.NEGATIVE_INFINITY,
                    false)));

        assertNoNonFiniteTokens(FORMATTER.toText(report));
        assertNoNonFiniteTokens(FORMATTER.toCsv(report));
        assertNoNonFiniteTokens(FORMATTER.toJson(report));

        String json = FORMATTER.toJson(report);
        assertTrue(json.contains("\"x\": null"));
        assertTrue(json.contains("\"simulatedSeconds\": null"));
        assertTrue(json.contains("\"tornadoes\": ["));
    }

    @Test
    public void reportCopiesItsRowsAndNotes() {
        List<WeatherReport.EventRow> events = new ArrayList<WeatherReport.EventRow>();
        events.add(new WeatherReport.EventRow("SPAWNED", 0.0D, 1L, -1L, 0.0D, 0.0D, "one"));
        List<String> notes = new ArrayList<String>(Arrays.asList("a"));

        WeatherReport report = new WeatherReport(9L, 1.0D, null, events, null, notes);
        events.add(new WeatherReport.EventRow("SPAWNED", 1.0D, 2L, -1L, 0.0D, 0.0D, "two"));
        notes.add("b");

        assertEquals(
            1,
            report.events()
                .size());
        assertEquals(
            1,
            report.notes()
                .size());
        assertEquals(
            0,
            report.storms()
                .size());
        assertEquals(
            0,
            report.environments()
                .size());
    }

    @Test
    public void scenarioRunAtFixedSeedIsReproducible() {
        WeatherReport first = new WeatherScenarioRunner().run(allModesScenario());
        WeatherReport second = new WeatherScenarioRunner().run(allModesScenario());

        assertEquals(first.simulatedSeconds(), second.simulatedSeconds(), 0.0D);
        assertEquals(first.seed(), 20240401L);
        assertEquals(
            6,
            first.storms()
                .size());
        assertEquals(FORMATTER.toText(first), FORMATTER.toText(second));
        assertEquals(FORMATTER.toCsv(first), FORMATTER.toCsv(second));
        assertEquals(FORMATTER.toJson(first), FORMATTER.toJson(second));

        assertModesPresent(first.storms());
        for (WeatherReport.StormRow row : first.storms()) {
            assertEquals("MATURE", row.stage());
            assertTrue(row.active());
            assertTrue(row.radius() > 0.0D);
            assertTrue(row.remainingSeconds() >= 0.0D);
        }

        assertEquals(
            1,
            first.environments()
                .size());
        WeatherReport.EnvironmentRow finalRow = first.environments()
            .get(0);
        assertEquals("final", finalRow.label());
        assertEquals(6, finalRow.stormCount());
        assertEquals(6, finalRow.activeStormCount());
        assertEquals(300.0D, finalRow.timeSeconds(), 1.0E-9D);
        assertEquals(300.0D, first.simulatedSeconds(), 1.0E-9D);
        assertEquals(
            6,
            first.events()
                .size());
        for (WeatherReport.EventRow event : first.events()) {
            assertEquals("SPAWNED", event.type());
            assertEquals(0.0D, event.timeSeconds(), 0.0D);
        }

        assertNoNonFiniteTokens(FORMATTER.toText(first));
        assertNoNonFiniteTokens(FORMATTER.toCsv(first));
        assertNoNonFiniteTokens(FORMATTER.toJson(first));
    }

    @Test
    public void scenarioCapturesScriptedCheckpointsInOrder() {
        WeatherScenario scenario = WeatherScenario.builder("checkpoints")
            .seed(5L)
            .stepSeconds(0.5D)
            .spawn(StormMode.SINGLE_CELL, 0.0D, 0.0D)
            .capture("spawned")
            .advance(10.0D)
            .capture("aged")
            .build();

        WeatherReport report = new WeatherScenarioRunner().run(scenario);
        assertEquals(
            3,
            report.environments()
                .size());
        assertEquals(
            "spawned",
            report.environments()
                .get(0)
                .label());
        assertEquals(
            0.0D,
            report.environments()
                .get(0)
                .timeSeconds(),
            0.0D);
        assertEquals(
            "aged",
            report.environments()
                .get(1)
                .label());
        assertEquals(
            10.0D,
            report.environments()
                .get(1)
                .timeSeconds(),
            1.0E-9D);
        assertEquals(
            "final",
            report.environments()
                .get(2)
                .label());
        assertEquals(10.0D, report.simulatedSeconds(), 1.0E-9D);
        assertEquals(
            1,
            report.events()
                .size());
        assertNotNull(
            report.environments()
                .get(2)
                .label());
    }

    @Test
    public void supercellRowAppendsTextUsesDetailCellAndAddsJsonObject() {
        WeatherReport report = supercellReport(false);

        String expectedText = "weather-report\n" + "seed=7\n"
            + "simulatedSeconds=10.000\n"
            + "notes (0):\n"
            + "storms (1):\n"
            + "  id=2 mode=SUPERCELL stage=MATURE x=300.000 z=-150.000 velocity=4.000 radius=120.000 intensity=0.900 remainingSeconds=600.000 type=RAIN hail=0.400 active=true supercell[moverHand=RIGHT rotation=0.750 mesocycloneRadius=200.000 srh0to1=240.000 occlusion=0.250 hookEcho=0.600 rfdNotch=0.300 wallCloud=0.500 overshootingTop=0.400 simulated=false]\n"
            + "events (0):\n"
            + "environments (0):\n";
        assertEquals(expectedText, FORMATTER.toText(report));
        assertEquals(expectedText, new WeatherReportFormatter().toText(supercellReport(false)));

        String csv = FORMATTER.toCsv(report);
        String[] csvLines = csv.split("\n", -1);
        assertEquals(FIXTURE_CSV_HEADER.trim(), csvLines[0]);
        String[] cells = csvLines[1].split(",", -1);
        assertEquals(WeatherReportFormatter.CSV_COLUMNS.size(), cells.length);
        assertEquals("SUPERCELL", cells[8]);
        assertEquals("true", cells[18]);
        assertEquals(
            "supercell moverHand=RIGHT rotation=0.750 mesocycloneRadius=200.000 srh0to1=240.000 occlusion=0.250 "
                + "hookEcho=0.600 rfdNotch=0.300 wallCloud=0.500 overshootingTop=0.400 simulated=false",
            cells[24]);
        assertEquals(csv, new WeatherReportFormatter().toCsv(supercellReport(false)));

        String json = FORMATTER.toJson(report);
        String expectedBlock = "      \"active\": true,\n" + "      \"supercell\": {\n"
            + "        \"moverHand\": \"RIGHT\",\n"
            + "        \"rotation\": 0.750,\n"
            + "        \"mesocycloneRadius\": 200.000,\n"
            + "        \"srh0to1\": 240.000,\n"
            + "        \"occlusion\": 0.250,\n"
            + "        \"hookEcho\": 0.600,\n"
            + "        \"rfdNotch\": 0.300,\n"
            + "        \"wallCloud\": 0.500,\n"
            + "        \"overshootingTop\": 0.400,\n"
            + "        \"simulated\": false\n"
            + "      }\n"
            + "    }";
        assertTrue(json.contains(expectedBlock));
        assertEquals(json, new WeatherReportFormatter().toJson(supercellReport(false)));
        assertNoNonFiniteTokens(FORMATTER.toText(report));
        assertNoNonFiniteTokens(csv);
        assertNoNonFiniteTokens(json);
    }

    @Test
    public void simulatedSupercellOmitsSimulatedFalseMarker() {
        WeatherReport report = supercellReport(true);
        String text = FORMATTER.toText(report);
        assertTrue(text.contains("supercell[moverHand=RIGHT"));
        assertTrue(text.contains("overshootingTop=0.400]"));
        assertFalse(text.contains("simulated=false"));

        String csv = FORMATTER.toCsv(report);
        String[] cells = csv.split("\n", -1)[1].split(",", -1);
        assertTrue(cells[24].startsWith("supercell moverHand=RIGHT"));
        assertFalse(cells[24].contains("simulated=false"));

        String json = FORMATTER.toJson(report);
        assertTrue(json.contains("\"supercell\": {"));
        assertTrue(json.contains("\"overshootingTop\": 0.400\n      }"));
        assertFalse(json.contains("\"simulated\""));
    }

    @Test
    public void legacySupercellRowKeepsLegacyRendering() {
        WeatherReport report = new WeatherReport(
            3L,
            1.0D,
            Collections.singletonList(
                new WeatherReport.StormRow(
                    2L,
                    "SUPERCELL",
                    "MATURE",
                    0.0D,
                    0.0D,
                    1.0D,
                    100.0D,
                    0.5D,
                    60.0D,
                    "RAIN",
                    0.0D,
                    true)),
            Collections.<WeatherReport.EventRow>emptyList());
        WeatherReport.StormRow row = report.storms()
            .get(0);
        assertFalse(row.hasSupercellMetrics());
        assertFalse(
            FORMATTER.toText(report)
                .contains("supercell["));
        assertFalse(
            FORMATTER.toJson(report)
                .contains("\"supercell\""));
        String[] cells = FORMATTER.toCsv(report)
            .split("\n", -1)[1].split(",", -1);
        assertEquals("", cells[24]);
    }

    @Test
    public void scenarioRunnerPopulatesSupercellRowsOnlyForSupercells() {
        WeatherScenario scenario = WeatherScenario.builder("supercell-runner")
            .seed(11L)
            .spawnMature(StormMode.SINGLE_CELL, 0.0D, 0.0D)
            .spawnMature(StormMode.SUPERCELL, 600.0D, 0.0D)
            .advance(10.0D)
            .build();
        WeatherReport report = new WeatherScenarioRunner().run(scenario);
        WeatherReport.StormRow single = null;
        WeatherReport.StormRow supercell = null;
        for (WeatherReport.StormRow row : report.storms()) {
            if ("SINGLE_CELL".equals(row.mode())) single = row;
            if ("SUPERCELL".equals(row.mode())) supercell = row;
        }
        assertNotNull(single);
        assertNotNull(supercell);
        assertFalse(single.hasSupercellMetrics());
        assertTrue(supercell.hasSupercellMetrics());
        assertTrue(supercell.simulated());
        assertEquals("NONE", supercell.moverHand());
        assertEquals(0.0D, supercell.rotation(), 1.0E-9D);
        String text = FORMATTER.toText(report);
        assertTrue(text.contains("mode=SUPERCELL"));
        assertTrue(text.contains("supercell[moverHand=NONE rotation=0.000"));
    }

    @Test
    public void tornadoRowsAreOmittedFromLegacyOutputWhenEmpty() {
        WeatherReport legacy = fixture();
        WeatherReport empty = new WeatherReport(
            42L,
            300.0D,
            legacy.storms(),
            legacy.events(),
            legacy.environments(),
            Collections.singletonList("fixed fixture"),
            Collections.<WeatherReport.TornadoRow>emptyList());

        assertEquals(FIXTURE_TEXT, FORMATTER.toText(empty));
        assertEquals(FORMATTER.toCsv(legacy), FORMATTER.toCsv(empty));
        assertEquals(FORMATTER.toJson(legacy), FORMATTER.toJson(empty));
        assertFalse(
            FORMATTER.toText(empty)
                .contains("tornado"));
        assertFalse(
            FORMATTER.toCsv(empty)
                .contains("tornado"));
        assertFalse(
            FORMATTER.toJson(empty)
                .contains("tornadoes"));
    }

    @Test
    public void tornadoRowsAppendDeterministicTextCsvDetailAndJsonArray() {
        WeatherReport report = new WeatherReport(
            7L,
            10.0D,
            Collections.<WeatherReport.StormRow>emptyList(),
            Collections.<WeatherReport.EventRow>emptyList(),
            Collections.<WeatherReport.EnvironmentRow>emptyList(),
            Collections.<String>emptyList(),
            Collections.singletonList(
                new WeatherReport.TornadoRow(
                    3L,
                    2L,
                    600.0D,
                    -20.0D,
                    "NASCENT",
                    0.5D,
                    24.0D,
                    20.0D,
                    0.75D,
                    30.0D,
                    42.0D,
                    "EF1",
                    45.0D,
                    false)));

        String text = FORMATTER.toText(report);
        String expectedLine = "  tornado id=3 parent=2 state=NASCENT x=600.000 z=-20.000 ageSeconds=45.000 "
            + "strength=0.500 radius=24.000 height=20.000 condensed=0.750 wind=30.000 peakWind=42.000 "
            + "ef=EF1 simulated=false\n";
        assertTrue(text.contains("tornadoes (1):\n"));
        assertTrue(text.endsWith(expectedLine));
        assertEquals(text, new WeatherReportFormatter().toText(report));

        String csv = FORMATTER.toCsv(report);
        String[] lines = csv.split("\n", -1);
        assertEquals(FIXTURE_CSV_HEADER.trim(), lines[0]);
        String[] cells = lines[1].split(",", -1);
        assertEquals(WeatherReportFormatter.CSV_COLUMNS.size(), cells.length);
        assertEquals("7", cells[0]);
        assertEquals("10.000", cells[1]);
        assertEquals("tornado", cells[2]);
        assertEquals("2", cells[6]);
        assertEquals("3", cells[7]);
        assertEquals("NASCENT", cells[9]);
        assertEquals("600.000", cells[10]);
        assertEquals("-20.000", cells[11]);
        assertEquals("24.000", cells[13]);
        assertEquals("0.500", cells[14]);
        assertEquals("true", cells[18]);
        assertEquals(
            "tornado id=3 parent=2 state=NASCENT strength=0.500 radius=24.000 height=20.000 condensed=0.750 "
                + "wind=30.000 peakWind=42.000 ef=EF1 ageSeconds=45.000 simulated=false",
            cells[24]);
        assertEquals(csv, new WeatherReportFormatter().toCsv(report));

        String json = FORMATTER.toJson(report);
        assertTrue(json.contains("  \"tornadoes\": [\n"));
        assertTrue(json.contains("      \"id\": 3,\n"));
        assertTrue(json.contains("      \"parentStormId\": 2,\n"));
        assertTrue(json.contains("      \"efProxy\": \"EF1\",\n"));
        assertTrue(json.contains("      \"simulated\": false\n"));
        assertEquals(json, new WeatherReportFormatter().toJson(report));
        assertNoNonFiniteTokens(text);
        assertNoNonFiniteTokens(csv);
        assertNoNonFiniteTokens(json);
    }

    @Test
    public void tornadoRowFactoryMarksOffscreenAndPausedParentHonestly() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(4)
                .maxStepSeconds(1.0D)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.75D));
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);

        WeatherReport.TornadoRow active = WeatherReportFactory.tornadoRow(tornado, parent);
        assertEquals(tornado.id(), active.id());
        assertEquals(parent.id(), active.parentStormId());
        assertEquals(TornadoStage.NASCENT.name(), active.stage());
        assertEquals("EFU", active.efProxy());
        assertTrue(active.simulated());

        simulation.tickSeconds(1.0D, Collections.<WeatherObserver>emptyList());
        assertFalse(parent.simulated());
        assertFalse(tornado.simulated());
        WeatherReport.TornadoRow paused = WeatherReportFactory.tornadoRow(tornado, parent);
        assertFalse(paused.simulated());
        assertEquals(active.id(), paused.id());
    }

    @Test
    public void scenarioRunnerPopulatesTornadoRowsWhenSimulationHasOne() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxSplitsPerStorm(0)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .singleCellProfile(StormProfile.singleCell(3000.0D, 3600.0D, 0.20D, 0.75D, 120.0D, 300.0D, 0.60D, 0.80D))
            .tornadoesEnabled(true)
            .tornadoGenesisForcingThreshold(0.12D)
            .tornadoMaintainForcingThreshold(0.08D)
            .tornadoDecayForcingThreshold(0.04D)
            .tornadoGenesisDwellSeconds(20.0D)
            .tornadoGenesisCooldownSeconds(120.0D)
            .tornadoMinSrh0to1(60.0D)
            .tornadoMinBulkShearMps(15.0D)
            .tornadoMinRotation(0.55D)
            .tornadoMinRfd(0.05D)
            .tornadoMinMoisture(0.35D)
            .build();
        WeatherScenario scenario = WeatherScenario.builder("tornado-runner")
            .seed(42L)
            .stepSeconds(1.0D)
            .config(config)
            .environment(new TornadoEnvironment())
            .spawnMature(StormMode.SINGLE_CELL, 0.0D, 0.0D)
            .advance(900.0D)
            .build();

        WeatherReport report = new WeatherScenarioRunner().run(scenario);
        assertEquals(
            1,
            report.tornados()
                .size());
        WeatherReport.TornadoRow row = report.tornados()
            .get(0);
        assertTrue(row.id() > 0L);
        assertTrue(row.parentStormId() > 0L);
        assertTrue(row.simulated());
        assertTrue(row.radius() > 0.0D);
        assertTrue(row.height() > 0.0D);
        assertNotNull(row.efProxy());
        assertTrue(
            FORMATTER.toText(report)
                .contains("tornado id="));
        assertTrue(
            FORMATTER.toJson(report)
                .contains("\"tornadoes\": ["));
        assertTrue(
            FORMATTER.toCsv(report)
                .contains(",tornado,"));
    }

    private static final class TornadoEnvironment implements StormEnvironment {

        private final VerticalWindProfile profile = new VerticalWindProfile(
            new double[] { 0.0D, 1000.0D, 3000.0D, 6000.0D },
            new double[] { 0.0D, 6.0D, 16.0D, 28.0D },
            new double[] { 12.0D, 12.0D, 7.0D, 0.0D });

        @Override
        public double windXMps(double x, double z, double timeSeconds) {
            return profile.surface().x;
        }

        @Override
        public double windZMps(double x, double z, double timeSeconds) {
            return profile.surface().z;
        }

        @Override
        public double moistureSupplyAt(double x, double z, double timeSeconds) {
            return 0.9D;
        }

        @Override
        public double temperatureAt(double x, double z, double timeSeconds) {
            return 0.75D;
        }

        @Override
        public double instabilityAt(double x, double z, double timeSeconds) {
            return 0.9D;
        }

        @Override
        public double frontLiftAt(double x, double z, double timeSeconds) {
            return 0.7D;
        }

        @Override
        public double capeJPerKg(double x, double z, double timeSeconds) {
            return 2200.0D;
        }

        @Override
        public double bulkShearMps(double x, double z, double timeSeconds) {
            return 30.0D;
        }

        @Override
        public boolean hasVerticalWindProfile() {
            return true;
        }

        @Override
        public VerticalWindProfile windProfileAt(double x, double z, double timeSeconds) {
            return profile;
        }

        @Override
        public StormMode preferredStormMode(double x, double z, double timeSeconds) {
            return StormMode.SUPERCELL;
        }
    }

    private static WeatherReport supercellReport(boolean simulated) {
        return new WeatherReport(
            7L,
            10.0D,
            Collections.singletonList(
                new WeatherReport.StormRow(
                    2L,
                    "SUPERCELL",
                    "MATURE",
                    300.0D,
                    -150.0D,
                    4.0D,
                    120.0D,
                    0.9D,
                    600.0D,
                    "RAIN",
                    0.4D,
                    true,
                    "RIGHT",
                    0.75D,
                    200.0D,
                    240.0D,
                    0.25D,
                    0.6D,
                    0.3D,
                    0.5D,
                    0.4D,
                    simulated)),
            Collections.<WeatherReport.EventRow>emptyList(),
            Collections.<WeatherReport.EnvironmentRow>emptyList(),
            Collections.<String>emptyList());
    }

    private static WeatherScenario allModesScenario() {
        return WeatherScenario.builder("all-modes")
            .seed(20240401L)
            .stepSeconds(1.0D)
            .spawnMature(StormMode.SINGLE_CELL, 0.0D, 0.0D)
            .spawnMature(StormMode.MULTICELL, 1500.0D, 0.0D)
            .spawnMature(StormMode.SUPERCELL, 3000.0D, 0.0D)
            .spawnMature(StormMode.SQUALL_LINE, 4500.0D, 0.0D)
            .spawnMature(StormMode.BOW_ECHO, 6000.0D, 0.0D)
            .spawnMature(StormMode.MCS, 7500.0D, 0.0D)
            .advance(300.0D)
            .note("fixed-seed scenario")
            .build();
    }

    private static void assertModesPresent(List<WeatherReport.StormRow> rows) {
        List<String> modes = new ArrayList<String>();
        for (WeatherReport.StormRow row : rows) {
            modes.add(row.mode());
        }
        for (StormMode mode : StormMode.values()) {
            assertTrue("missing mode " + mode, modes.contains(mode.name()));
        }
    }

    private static WeatherReport fixture() {
        return new WeatherReport(
            42L,
            300.0D,
            Collections.singletonList(
                new WeatherReport.StormRow(
                    1L,
                    "SINGLE_CELL",
                    "MATURE",
                    100.0D,
                    -200.0D,
                    2.5D,
                    64.0D,
                    0.75D,
                    120.0D,
                    "RAIN",
                    0.1D,
                    true)),
            Collections.singletonList(new WeatherReport.EventRow("SPAWNED", 0.0D, 1L, -1L, 100.0D, -200.0D, "spawned")),
            Collections.singletonList(new WeatherReport.EnvironmentRow("final", 300.0D, 1, 1, 0.75D, 0L, 1)),
            Collections.singletonList("fixed fixture"));
    }

    private static void assertNoNonFiniteTokens(String output) {
        assertFalse(output.contains("NaN"));
        assertFalse(output.contains("Infinity"));
    }
}
