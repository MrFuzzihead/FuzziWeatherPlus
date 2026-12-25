package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SupercellGoldenScenarioTest.HodographEnvironment;

/** Loose M6.2a performance and cap guards for tornado integration with a dozen supercells. */
public class TornadoPerformanceTest {

    @Test
    public void twelveSupercellsWithTornadoesStayFiniteCappedAndWithinLooseBudget() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxSplitsPerStorm(0)
            .maxStorms(12)
            .maxStepSeconds(1.0D)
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
        WeatherSimulation simulation = new WeatherSimulation(123L, config, HodographEnvironment.clockwise());
        for (int i = 0; i < 12; i++) {
            simulation.spawnMatureStorm(StormMode.SUPERCELL, i * 2000.0D, 0.0D);
        }

        int globalCap = (int) Math.min(64L, (long) config.maxStorms() * (long) config.tornadoMaxActivePerSupercell());
        long start = System.nanoTime();
        int maxTornadosObserved = 0;
        for (int second = 0; second < 500; second++) {
            simulation.tickSeconds(1.0D);
            int stormCount = simulation.field()
                .size();
            int tornadoCount = simulation.tornados()
                .size();
            maxTornadosObserved = Math.max(maxTornadosObserved, tornadoCount);
            assertTrue("storm count must stay at or below maxStorms", stormCount <= 12);
            assertTrue("tornado count must stay at or below the global cap", tornadoCount <= globalCap);
        }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000L;

        assertEquals(
            12,
            simulation.field()
                .size());
        assertTrue("twelve supercells should generate tornadoes", maxTornadosObserved > 0);
        assertTrue("tornado count should respect the global cap", maxTornadosObserved <= globalCap);
        assertTrue("tornado count cap should equal the 12-storm envelope", globalCap == 12);
        assertTrue("500s with 12 supercells and tornadoes took " + elapsedMillis + "ms", elapsedMillis < 15_000L);
        assertTrue(
            simulation.events()
                .size() <= 4096);

        Set<Long> stormIds = new HashSet<Long>();
        for (Storm storm : simulation.field()
            .storms()) {
            stormIds.add(Long.valueOf(storm.id()));
            assertTrue(Double.isFinite(storm.x()));
            assertTrue(Double.isFinite(storm.z()));
            assertTrue(Double.isFinite(storm.radiusMeters()));
            assertTrue(Double.isFinite(storm.intensity()));
            assertTrue(
                Double.isFinite(
                    storm.rotation()
                        .strength()));
        }
        Set<Long> tornadoIds = new HashSet<Long>();
        for (Tornado tornado : simulation.tornados()) {
            assertTrue("duplicate tornado id", tornadoIds.add(Long.valueOf(tornado.id())));
            assertTrue(
                "tornado parent must be an active storm",
                stormIds.contains(Long.valueOf(tornado.parentStormId())));
            assertTrue(Double.isFinite(tornado.x()));
            assertTrue(Double.isFinite(tornado.z()));
            assertTrue(Double.isFinite(tornado.vxBlocksPerSecond()));
            assertTrue(Double.isFinite(tornado.vzBlocksPerSecond()));
            assertTrue(Double.isFinite(tornado.ageSeconds()));
            assertTrue(Double.isFinite(tornado.strength()));
            assertTrue(tornado.strength() >= 0.0D && tornado.strength() <= 1.0D);
            assertTrue(Double.isFinite(tornado.radiusMeters()));
            assertTrue(tornado.radiusMeters() <= config.tornadoMaxRadiusMeters() + 1.0E-9D);
            assertTrue(tornado.heightMeters() >= Tornado.MIN_HEIGHT - 1.0E-9D);
            assertTrue(tornado.heightMeters() <= Tornado.MAX_HEIGHT + 1.0E-9D);
            assertTrue(Double.isFinite(tornado.windMps()));
            assertTrue(Double.isFinite(tornado.peakWindMps()));
            assertTrue(tornado.peakWindMps() >= 0.0D && tornado.peakWindMps() <= 200.0D);
            assertTrue(
                Math.hypot(tornado.vxBlocksPerSecond(), tornado.vzBlocksPerSecond())
                    <= config.tornadoMaxSpeedBlocksPerSecond() + 1.0E-9D);
            assertTrue(Double.isFinite(tornado.pathDistanceMeters()));
            assertTrue(tornado.pathDistanceMeters() >= 0.0D);
        }
    }
}
