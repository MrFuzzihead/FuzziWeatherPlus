package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

public class HazardMonitorTest {

    private static WeatherSimulation simulation() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .tornadoesEnabled(true)
            .build();
        return new WeatherSimulation(42L, config, new ConstantStormEnvironment(6.0D, 0.0D, 0.9D, 0.7D, 0.9D));
    }

    private static HazardConfig hazards(double duration) {
        return HazardConfig.builder()
            .enabled(true)
            .tornadoDurationSeconds(duration)
            .downburstDurationSeconds(duration)
            .hailDurationSeconds(duration)
            .floodDurationSeconds(duration)
            .lightningDurationSeconds(duration)
            .downburstMinDowndraft01(0.0D)
            .downburstMinWindMps(1.0D)
            .hailMinIntensity01(0.05D)
            .floodMinRainRate01(0.1D)
            .tornadoMinPeakWindMps(0.0D)
            .lightningRadiusMeters(200.0D)
            .build();
    }

    @Test
    public void observedHazardsCoverTornadoWindHailFloodAndLightning() {
        WeatherSimulation simulation = simulation();
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        simulation.tickSeconds(20.0D);
        Tornado tornado = simulation.spawnTestTornado(storm);
        assertTrue(tornado != null);
        HazardMonitor monitor = new HazardMonitor(hazards(60.0D));
        monitor.update(
            20.0D,
            simulation.field()
                .storms(),
            simulation.tornados(),
            Arrays.asList(new LightningStrike(storm.id(), 120.0D, -40.0D, 19.0D, 0.8D)),
            45.0D,
            0.9D,
            0.8D);
        int tornadoCount = monitor.countByType(HazardType.TORNADO, true, 20.0D);
        int windCount = monitor.countByType(HazardType.DOWNBURST_WIND, true, 20.0D);
        int hailCount = monitor.countByType(HazardType.HAIL, true, 20.0D);
        int floodCount = monitor.countByType(HazardType.HEAVY_RAIN_FLASH_FLOOD, true, 20.0D);
        int lightningCount = monitor.countByType(HazardType.LIGHTNING_RISK, true, 20.0D);
        assertEquals(1, tornadoCount);
        assertTrue(windCount >= 1);
        assertTrue(hailCount >= 1);
        assertTrue(floodCount >= 1);
        assertEquals(1, lightningCount);
        for (ObservedHazard hazard : monitor.activeHazards(20.0D)) {
            assertTrue(Double.isFinite(hazard.centerX));
            assertTrue(Double.isFinite(hazard.centerZ));
            assertTrue(hazard.radiusMeters > 0.0D && hazard.radiusMeters <= monitor.config().maxRadiusMeters);
            assertTrue(hazard.lengthMeters >= 0.0D && hazard.lengthMeters <= monitor.config().maxLengthMeters);
            assertTrue(hazard.expiresAtSeconds > hazard.lastObservedAtSeconds);
            assertTrue(hazard.contains(hazard.centerX, hazard.centerZ));
        }
        double expectedBearing = ForecastEngine.bearingDegrees(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
        for (ObservedHazard hazard : monitor.hazards()) {
            if (hazard.type == HazardType.DOWNBURST_WIND || hazard.type == HazardType.HAIL) {
                assertEquals(expectedBearing, hazard.headingDegrees, 1.0E-6D);
            }
        }
        ObservedHazard tornadoHazard = null;
        for (ObservedHazard hazard : monitor.hazards()) {
            if (hazard.type == HazardType.TORNADO) tornadoHazard = hazard;
        }
        assertTrue(tornadoHazard != null);
        assertEquals(storm.id(), tornadoHazard.sourceStormId);
        assertEquals(tornado.id(), tornadoHazard.sourceTornadoId);
        assertTrue(tornadoHazard.severity.isAtLeast(HazardSeverity.MINOR));
    }

    @Test
    public void hazardsExpireAfterBoundedDurationAndDoNotRefreshWhenPaused() {
        WeatherSimulation simulation = simulation();
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        simulation.tickSeconds(10.0D);
        HazardMonitor monitor = new HazardMonitor(hazards(30.0D));
        monitor.update(
            10.0D,
            simulation.field()
                .storms(),
            simulation.tornados(),
            Arrays.asList(new LightningStrike(storm.id(), 0.0D, 0.0D, 10.0D, 0.6D)),
            40.0D,
            0.8D,
            0.5D);
        int active = monitor.activeCount(10.0D);
        assertTrue(active > 0);
        // Pause the storm offscreen; monitor must not create/refresh hazards while it remains paused.
        simulation.tickSeconds(5.0D, Collections.emptyList());
        assertFalse(storm.simulated());
        monitor.update(
            20.0D,
            simulation.field()
                .storms(),
            simulation.tornados(),
            null,
            0.0D,
            0.0D,
            0.0D);
        assertEquals(active, monitor.activeCount(20.0D));
        monitor.update(41.0D, Collections.<Storm>emptyList(), Collections.<Tornado>emptyList(), null, 0.0D, 0.0D, 0.0D);
        assertEquals(0, monitor.activeCount(41.0D));
        int inactive = 0;
        for (ObservedHazard hazard : monitor.hazards()) {
            if (!hazard.active) inactive++;
        }
        assertEquals(
            monitor.hazards()
                .size(),
            inactive);
    }

    @Test
    public void pausedStormAndTornadoDoNotCreateInventedHazards() {
        WeatherSimulation simulation = simulation();
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        simulation.tickSeconds(5.0D, Collections.emptyList());
        Tornado tornado = simulation.spawnTestTornado(storm);
        assertTrue(tornado == null);
        HazardMonitor monitor = new HazardMonitor(hazards(60.0D));
        monitor.update(
            0.0D,
            simulation.field()
                .storms(),
            simulation.tornados(),
            Arrays.asList(
                new LightningStrike(storm.id(), 0.0D, 0.0D, 0.0D, 1.0D),
                new LightningStrike(storm.id(), 0.0D, 0.0D, 10.0D, 1.0D)),
            80.0D,
            1.0D,
            1.0D);
        assertEquals(
            0,
            monitor.hazards()
                .size());
    }

    @Test
    public void hazardSnapshotRoundTripsAndRejectsMalformedState() {
        HazardMonitor monitor = new HazardMonitor(hazards(60.0D));
        monitor.update(
            5.0D,
            Collections.<Storm>emptyList(),
            Collections.<Tornado>emptyList(),
            Arrays.asList(new LightningStrike(7L, 30.0D, -20.0D, 5.0D, 0.9D)),
            0.0D,
            0.0D,
            0.0D);
        HazardMonitor.Snapshot snapshot = monitor.snapshot();
        HazardMonitor restored = new HazardMonitor(hazards(60.0D));
        restored.restore(snapshot);
        assertEquals(
            monitor.hazards()
                .size(),
            restored.hazards()
                .size());
        assertEquals(monitor.timeSeconds(), restored.timeSeconds(), 0.0D);
        assertEquals(
            monitor.activeHazards(5.0D)
                .get(0).type,
            restored.activeHazards(5.0D)
                .get(0).type);
        assertTrue(
            restored.hazards()
                .get(0)
                .contains(30.0D, -20.0D));
        HazardMonitor.Snapshot next = restored.snapshot();
        assertTrue(
            next.hazards.get(0).expiresAtSeconds == monitor.hazards()
                .get(0).expiresAtSeconds);
        int kept = restored.hazards()
            .size();
        double keptTime = restored.timeSeconds();
        try {
            restored.restore(
                new HazardMonitor.Snapshot(
                    99.0D,
                    9L,
                    Arrays.asList(
                        restored.hazards()
                            .get(0),
                        null)));
            fail("expected null hazard entry rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        assertEquals(
            "failed restore must not mutate previous hazard state",
            kept,
            restored.hazards()
                .size());
        assertEquals(keptTime, restored.timeSeconds(), 0.0D);
        try {
            restored.restore(new HazardMonitor.Snapshot(Double.NaN, 1L, Collections.<ObservedHazard>emptyList()));
            fail("expected non-finite hazard snapshot rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            restored.restore(new HazardMonitor.Snapshot(1.0D, 1L, null));
            fail("expected null hazard list rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void hazardCapAndGeometryStayBounded() {
        HazardConfig config = HazardConfig.builder()
            .enabled(true)
            .maxHazards(8)
            .lightningDurationSeconds(60.0D)
            .lightningRadiusMeters(5000.0D)
            .maxRadiusMeters(100.0D)
            .build();
        HazardMonitor monitor = new HazardMonitor(config);
        for (int i = 0; i < 20; i++) {
            monitor.update(
                i,
                Collections.<Storm>emptyList(),
                Collections.<Tornado>emptyList(),
                Collections.singletonList(new LightningStrike(i, i * 10.0D, 0.0D, i, 1.0D)),
                0.0D,
                0.0D,
                0.0D);
        }
        assertTrue(
            monitor.hazards()
                .size() <= 8);
        for (ObservedHazard hazard : monitor.hazards()) {
            assertTrue(hazard.radiusMeters <= 100.0D);
            assertTrue(HazardMonitorStatus.finite(hazard));
        }
    }

    private static final class HazardMonitorStatus {

        static boolean finite(ObservedHazard hazard) {
            return Double.isFinite(hazard.centerX) && Double.isFinite(hazard.centerZ)
                && Double.isFinite(hazard.radiusMeters)
                && Double.isFinite(hazard.lengthMeters)
                && Double.isFinite(hazard.intensity01);
        }
    }
}
