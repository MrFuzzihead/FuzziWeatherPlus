package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SupercellGoldenScenarioTest.HodographEnvironment;

/** Loose M6.1 performance and scaling guards for supercell dynamics. */
public class SupercellPerformanceTest {

    @Test
    public void twelveSupercellsStayFiniteAndCappedWithinLooseBudget() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(12)
            .maxStepSeconds(1.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(123L, config, HodographEnvironment.clockwise());
        for (int i = 0; i < 12; i++) {
            simulation.spawnMatureStorm(StormMode.SUPERCELL, i * 2000.0D, 0.0D);
        }

        long start = System.nanoTime();
        for (int second = 0; second < 300; second++) {
            simulation.tickSeconds(1.0D);
            assertTrue(
                "storm count must stay at or below maxStorms",
                simulation.field()
                    .size() <= 12);
        }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000L;

        assertEquals(
            12,
            simulation.field()
                .size());
        assertTrue("300s with 12 supercells took " + elapsedMillis + "ms", elapsedMillis < 5000L);
        assertTrue(
            simulation.events()
                .size() <= 4096);
        for (Storm storm : simulation.field()
            .storms()) {
            assertFiniteAndBounded(storm, config);
        }
    }

    @Test
    public void splitHeavyOneHourStressStaysCappedAndBounded() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(12)
            .maxStepSeconds(1.0D)
            .maxSplitGeneration(3)
            .maxSplitsPerStorm(4)
            .splitCooldownSeconds(1.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(11L, config, HodographEnvironment.clockwise());
        for (int i = 0; i < 4; i++) {
            simulation.spawnMatureStorm(StormMode.SUPERCELL, i * 3000.0D, 0.0D);
        }

        long start = System.nanoTime();
        int maxObservedSize = 0;
        for (int minute = 0; minute < 60; minute++) {
            simulation.tickSeconds(60.0D);
            int size = simulation.field()
                .size();
            maxObservedSize = Math.max(maxObservedSize, size);
            assertTrue("storm count exceeded maxStorms: " + size, size <= config.maxStorms());
            Set<Long> activeIds = new HashSet<Long>();
            for (Storm storm : simulation.field()
                .storms()) {
                assertTrue("duplicate active storm id", activeIds.add(Long.valueOf(storm.id())));
                assertFiniteAndBounded(storm, config);
                assertTrue(storm.splitGeneration() <= config.maxSplitGeneration());
                assertTrue(storm.splitsUsed() <= config.maxSplitsPerStorm());
            }
        }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000L;

        Set<Long> splitChildIds = new HashSet<Long>();
        int splits = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type != SimulationEvent.Type.SPLIT) continue;
            splits++;
            assertTrue("duplicate split child id", splitChildIds.add(Long.valueOf(event.otherStormId)));
            assertTrue(event.stormId != event.otherStormId);
        }
        assertTrue("favorable stress should produce splits", splits > 0);
        assertTrue("split count should stay bounded", splits <= 128);
        assertTrue(
            "event log should stay bounded",
            simulation.events()
                .size() <= 4096);
        assertTrue(maxObservedSize <= config.maxStorms());
        assertTrue("1h split-heavy stress took " + elapsedMillis + "ms", elapsedMillis < 10_000L);
    }

    @Test
    public void kinematicsRefreshCadenceSamplingStaysNearConfiguredInterval() {
        HodographEnvironment environment = HodographEnvironment.clockwise();
        double refreshSeconds = 5.0D;
        double durationSeconds = 300.0D;
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(12)
            .maxStepSeconds(1.0D)
            .kinematicsRefreshSeconds(refreshSeconds)
            .maxSplitsPerStorm(0)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(123L, config, environment);
        for (int i = 0; i < 12; i++) {
            simulation.spawnMatureStorm(StormMode.SUPERCELL, i * 2000.0D, 0.0D);
        }
        environment.resetProfileCalls();

        for (int second = 0; second < (int) durationSeconds; second++) {
            simulation.tickSeconds(1.0D);
        }

        long calls = environment.profileCalls();
        long expectedPerStorm = (long) (durationSeconds / refreshSeconds);
        long expectedTotal = 12L * expectedPerStorm;
        long tolerance = 12L * 2L;
        assertTrue(
            "profile calls " + calls + " should stay near " + expectedTotal,
            calls >= expectedTotal - tolerance && calls <= expectedTotal + tolerance);
        assertTrue("profile calls must be far below one per storm tick", calls < 12L * (long) durationSeconds / 2L);
        for (Storm storm : simulation.field()
            .storms()) {
            assertTrue(
                storm.kinematics()
                    .available());
        }
    }

    @Test
    public void twelveSupercellProxiesStayInsideTwelveBoxes() {
        for (int i = 0; i < 12; i++) {
            SyncedStorm storm = new SyncedStorm(
                1L + i,
                i * 100.0D,
                0.0D,
                260.0D + i * 5.0D,
                0.80F,
                PrecipitationType.RAIN,
                StormMode.SUPERCELL,
                0.60F,
                1.0F,
                0.0F,
                LifecycleStage.MATURE,
                10.0D,
                2.0D,
                1800.0D,
                0.70F,
                true,
                0.90F,
                0.0F,
                0.0F,
                0.0D,
                0.0D,
                MoverHand.RIGHT,
                StormRotation.Stage.MATURE,
                0.75F,
                280.0F,
                40.0F,
                -30.0F,
                0.25F,
                0.35F,
                0.55F,
                0.45F,
                0.50F,
                0.35F,
                0.40F);
            List<CloudProxyGeometry.Box> boxes = SupercellProxyGeometry.boxesFor(storm, 64.0D);
            assertTrue("supercell proxy should produce boxes", !boxes.isEmpty());
            assertTrue("supercell proxy boxes <= 12 but was " + boxes.size(), boxes.size() <= 12);
            assertTrue(boxes.size() <= CloudProxyGeometry.MAX_BOXES);
        }
    }

    private static void assertFiniteAndBounded(Storm storm, SimulationConfig config) {
        assertTrue(Double.isFinite(storm.x()));
        assertTrue(Double.isFinite(storm.z()));
        assertTrue(Double.isFinite(storm.radiusMeters()));
        assertTrue(Double.isFinite(storm.intensity()));
        assertTrue(Double.isFinite(storm.ageSeconds()));
        assertTrue(
            Double.isFinite(
                storm.rotation()
                    .strength()));
        assertTrue(
            Double.isFinite(
                storm.rotation()
                    .mesocycloneRadiusMeters()));
        assertTrue(
            storm.rotation()
                .strength() >= 0.0D
                && storm.rotation()
                    .strength() <= 1.0D);
        assertTrue(
            storm.rotation()
                .mesocycloneRadiusMeters() >= StormRotation.MIN_MESOCYCLONE_RADIUS_METERS - 1.0E-9D);
        assertTrue(
            storm.rotation()
                .mesocycloneRadiusMeters() <= StormRotation.MAX_MESOCYCLONE_RADIUS_METERS + 1.0E-9D);
        assertTrue(Double.isFinite(storm.vxBlocksPerSecond()));
        assertTrue(Double.isFinite(storm.vzBlocksPerSecond()));
        assertTrue(
            Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond())
                <= config.maxMotionBlocksPerSecond() + 1.0E-9D);
    }
}
