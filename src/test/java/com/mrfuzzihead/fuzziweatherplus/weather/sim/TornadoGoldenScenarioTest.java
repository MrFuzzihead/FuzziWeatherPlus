package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SupercellGoldenScenarioTest.HodographEnvironment;

/**
 * Golden M6.2a tornado scenario: a fixed-seed mature supercell in the synthetic veering hodograph environment must
 * produce a linked, bounded, purely simulated tornado that advances through tornado stages. Snapshot restore from
 * mid-life must reproduce the same future tornado state and events.
 */
public class TornadoGoldenScenarioTest {

    private static final long SEED = 42L;
    private static final double EPS = 1.0E-9D;

    private static SimulationConfig goldenTornadoConfig() {
        return SimulationConfig.builder()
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
    }

    private static int countEvents(WeatherSimulation simulation, SimulationEvent.Type type) {
        int count = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type == type) count++;
        }
        return count;
    }

    @Test
    public void favorableVeeringScenarioReachesTornadoStagesAndStaysBounded() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            goldenTornadoConfig(),
            HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        assertNotNull(parent);

        int genesisSecond = -1;
        long tornadoId = -1L;
        int highestStageOrdinal = TornadoStage.NASCENT.ordinal();
        double maxPathDistance = 0.0D;
        for (int second = 1; second <= 900; second++) {
            int eventsBefore = simulation.events()
                .size();
            simulation.tickSeconds(1.0D);
            if (genesisSecond < 0) {
                for (int i = eventsBefore; i < simulation.events()
                    .size(); i++) {
                    SimulationEvent event = simulation.events()
                        .get(i);
                    if (event.type != SimulationEvent.Type.TORNADO_GENESIS) continue;
                    genesisSecond = second;
                    tornadoId = event.otherStormId;
                    assertEquals(parent.id(), event.stormId);
                    assertTrue(event.detail.contains("RIGHT"));
                    assertTrue(event.detail.contains("NASCENT"));
                    assertTrue(event.detail.contains("ef="));
                }
            }
            if (tornadoId < 0L || simulation.tornados()
                .isEmpty()) continue;
            Tornado tornado = simulation.tornadoById(tornadoId);
            assertNotNull(tornado);
            assertEquals(parent.id(), tornado.parentStormId());
            assertTrue(Double.isFinite(tornado.x()));
            assertTrue(Double.isFinite(tornado.z()));
            assertTrue(Double.isFinite(tornado.strength()));
            assertTrue(tornado.strength() >= 0.0D && tornado.strength() <= 1.0D);
            assertTrue(Double.isFinite(tornado.radiusMeters()));
            assertTrue(
                tornado.radiusMeters() <= simulation.config()
                    .tornadoMaxRadiusMeters() + EPS);
            assertTrue(tornado.heightMeters() >= Tornado.MIN_HEIGHT - EPS);
            assertTrue(tornado.heightMeters() <= Tornado.MAX_HEIGHT + EPS);
            assertTrue(tornado.peakWindMps() >= 0.0D && tornado.peakWindMps() <= 200.0D);
            assertEquals(TornadoIntensity.fromPeakWindMps(tornado.peakWindMps()), tornado.intensity());
            assertNotNull(tornado.intensity());
            assertNotNull(tornado.currentIntensity());
            highestStageOrdinal = Math.max(
                highestStageOrdinal,
                tornado.stage()
                    .ordinal());
            maxPathDistance = Math.max(maxPathDistance, tornado.pathDistanceMeters());
            assertTrue(tornado.pathDistanceMeters() >= 0.0D && Double.isFinite(tornado.pathDistanceMeters()));

            double meso = parent.rotation()
                .mesocycloneRadiusMeters();
            double maxTrack = Math.max(0.0D, Math.min(0.85D * parent.radiusMeters(), 1.25D * meso + 40.0D));
            double hardTrack = Tornado.MAX_TRACK_HARD_FACTOR * maxTrack;
            double offset = Math.hypot(tornado.x() - parent.x(), tornado.z() - parent.z());
            assertTrue("tornado offset " + offset + " exceeded " + hardTrack, offset <= hardTrack + 1.0E-6D);
        }

        assertTrue("golden supercell should promote and generate a tornado", genesisSecond > 0);
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertTrue(
            "tornado should advance past NASCENT into ORGANIZING",
            highestStageOrdinal >= TornadoStage.ORGANIZING.ordinal());
        assertTrue("tornado should have moved along its path", maxPathDistance > 0.0D);
        assertEquals(2L, simulation.nextTornadoId());
        assertEquals(
            1,
            parent.tornadogenesis()
                .spawnedCount());
        // Pure headless state only: no Minecraft world/block/entity references exist in this simulation.
        assertTrue(countEvents(simulation, SimulationEvent.Type.TORNADO_STAGE) >= 1);
    }

    @Test
    public void snapshotRestoreMatchesFutureGoldenTornadoEvents() {
        WeatherSimulation original = new WeatherSimulation(
            SEED,
            goldenTornadoConfig(),
            HodographEnvironment.clockwise());
        Storm originalParent = original.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        long tornadoId = -1L;
        for (int second = 1; second <= 600 && tornadoId < 0L; second++) {
            original.tickSeconds(1.0D);
            if (!original.tornados()
                .isEmpty()) {
                tornadoId = original.tornados()
                    .get(0)
                    .id();
            }
        }
        assertTrue("golden tornado should exist before snapshot", tornadoId > 0L);
        for (int second = 0; second < 40; second++) {
            original.tickSeconds(1.0D);
        }
        WeatherSnapshot snapshot = original.snapshot();
        int eventStart = original.events()
            .size();
        assertEquals(1, snapshot.tornados.size());
        Tornado originalTornado = original.tornadoById(tornadoId);

        WeatherSimulation restored = new WeatherSimulation(
            SEED,
            goldenTornadoConfig(),
            HodographEnvironment.clockwise());
        restored.restore(snapshot);
        assertEquals(snapshot.nextTornadoId, restored.nextTornadoId());
        assertEquals(
            1,
            restored.tornados()
                .size());
        assertNotNull(restored.tornadoById(tornadoId));

        for (int second = 0; second < 150; second++) {
            original.tickSeconds(1.0D);
            restored.tickSeconds(1.0D);
        }

        assertEquals(
            1,
            original.tornados()
                .size());
        assertEquals(
            1,
            restored.tornados()
                .size());
        Tornado expected = original.tornadoById(tornadoId);
        Tornado actual = restored.tornadoById(tornadoId);
        assertNotNull(expected);
        assertNotNull(actual);
        assertEquals(originalTornado.id(), expected.id());
        assertEquals(expected.parentStormId(), actual.parentStormId());
        assertEquals(expected.x(), actual.x(), EPS);
        assertEquals(expected.z(), actual.z(), EPS);
        assertEquals(expected.vxBlocksPerSecond(), actual.vxBlocksPerSecond(), EPS);
        assertEquals(expected.vzBlocksPerSecond(), actual.vzBlocksPerSecond(), EPS);
        assertEquals(expected.ageSeconds(), actual.ageSeconds(), EPS);
        assertEquals(expected.stage(), actual.stage());
        assertEquals(expected.stageSeconds(), actual.stageSeconds(), EPS);
        assertEquals(expected.strength(), actual.strength(), EPS);
        assertEquals(expected.radiusMeters(), actual.radiusMeters(), EPS);
        assertEquals(expected.heightMeters(), actual.heightMeters(), EPS);
        assertEquals(expected.tiltX(), actual.tiltX(), EPS);
        assertEquals(expected.tiltZ(), actual.tiltZ(), EPS);
        assertEquals(expected.condensation01(), actual.condensation01(), EPS);
        assertEquals(expected.windMps(), actual.windMps(), EPS);
        assertEquals(expected.peakWindMps(), actual.peakWindMps(), EPS);
        assertEquals(expected.forcing01(), actual.forcing01(), EPS);
        assertEquals(expected.pathDistanceMeters(), actual.pathDistanceMeters(), EPS);
        assertEquals(expected.pathPhase(), actual.pathPhase(), EPS);
        assertEquals(expected.transitionCount(), actual.transitionCount());
        assertEquals(expected.lastReason(), actual.lastReason());
        assertEquals(original.nextTornadoId(), restored.nextTornadoId());

        Storm restoredParent = restored.field()
            .storms()
            .get(0);
        assertEquals(originalParent.x(), restoredParent.x(), EPS);
        assertEquals(originalParent.z(), restoredParent.z(), EPS);
        assertEquals(
            originalParent.tornadogenesis()
                .spawnedCount(),
            restoredParent.tornadogenesis()
                .spawnedCount());

        List<SimulationEvent> originalFuture = original.events()
            .subList(
                eventStart,
                original.events()
                    .size());
        List<SimulationEvent> restoredFuture = restored.events();
        assertEquals(originalFuture.size(), restoredFuture.size());
        boolean sawTornadoStage = false;
        for (int i = 0; i < originalFuture.size(); i++) {
            SimulationEvent a = originalFuture.get(i);
            SimulationEvent b = restoredFuture.get(i);
            assertEquals(a.type, b.type);
            assertEquals(a.timeSeconds, b.timeSeconds, EPS);
            assertEquals(a.stormId, b.stormId);
            assertEquals(a.otherStormId, b.otherStormId);
            assertEquals(a.x, b.x, EPS);
            assertEquals(a.z, b.z, EPS);
            assertEquals(a.detail, b.detail);
            if (a.type == SimulationEvent.Type.TORNADO_STAGE) sawTornadoStage = true;
        }
        assertTrue("golden future should contain a tornado stage transition", sawTornadoStage);
    }
}
