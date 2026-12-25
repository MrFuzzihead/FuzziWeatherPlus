package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassType;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;

/**
 * Guards the M6.1 concurrency fix: the server thread samples {@link WeatherField#intensityAt} while a
 * worker thread spawns, ticks and clears storms. A snapshot returned by {@link WeatherField#storms()} must
 * never be mutated by a later add, remove or clear.
 */
public class WeatherFieldConcurrencyTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);
    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);
    private static final SimulationConfig SIMULATION = SimulationConfig.builder()
        .autoSpawn(false)
        .build();

    private static WeatherSimulation simulation(int maxStorms) {
        return new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(maxStorms)
                .build(),
            ENV);
    }

    @Test
    public void capturedSnapshotIsUnchangedByAddRemoveAndClear() {
        WeatherSimulation simulation = simulation(16);
        Storm first = simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        assertTrue(first != null);

        List<Storm> captured = simulation.field()
            .storms();
        assertEquals(1, captured.size());

        Storm second = simulation.spawnStorm(StormMode.SINGLE_CELL, 1000.0D, 0.0D);
        assertTrue(second != null);
        assertEquals(
            2,
            simulation.field()
                .size());
        assertEquals(1, captured.size());
        assertEquals(first, captured.get(0));
        // The captured snapshot remains iterable after the mutation.
        int iterated = 0;
        for (Storm storm : captured) {
            assertTrue(storm != null);
            iterated++;
        }
        assertEquals(1, iterated);

        simulation.field()
            .remove(first);
        assertEquals(
            1,
            simulation.field()
                .size());
        assertEquals(1, captured.size());
        assertEquals(first, captured.get(0));

        simulation.clear();
        assertEquals(
            0,
            simulation.field()
                .size());
        assertTrue(
            simulation.field()
                .isEmpty());
        assertEquals(1, captured.size());
        assertEquals(first, captured.get(0));
    }

    @Test
    public void stormsSnapshotIsUnmodifiable() {
        WeatherSimulation simulation = simulation(4);
        simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        List<Storm> snapshot = simulation.field()
            .storms();
        try {
            snapshot.clear();
            fail("storms() snapshot must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            // Expected.
        }
        assertEquals(
            1,
            simulation.field()
                .size());
    }

    @Test
    public void eventsSnapshotIsUnchangedByLaterSpawns() {
        WeatherSimulation simulation = simulation(8);
        simulation.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        List<SimulationEvent> captured = simulation.events();
        assertEquals(1, captured.size());

        simulation.spawnStorm(StormMode.SINGLE_CELL, 1000.0D, 0.0D);
        assertEquals(
            2,
            simulation.events()
                .size());
        assertEquals(1, captured.size());
        try {
            captured.clear();
            fail("events() snapshot must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            // Expected.
        }
    }

    @Test
    public void concurrentSpawnClearAndSamplingDoesNotThrow() throws Exception {
        final WeatherSimulation simulation = simulation(32);
        final Queue<Throwable> failures = new ConcurrentLinkedQueue<Throwable>();
        final CountDownLatch start = new CountDownLatch(1);

        Runnable mutator = new Runnable() {

            @Override
            public void run() {
                try {
                    start.await();
                    for (int i = 0; i < 50; i++) {
                        simulation.spawnStorm(StormMode.SINGLE_CELL, (i % 8) * 1000.0D, (i % 4) * 1000.0D);
                        simulation.tickSeconds(0.5D);
                        if (i % 10 == 9) simulation.clear();
                    }
                } catch (Throwable t) {
                    failures.add(t);
                }
            }
        };

        Runnable reader = new Runnable() {

            @Override
            public void run() {
                try {
                    start.await();
                    for (int i = 0; i < 50; i++) {
                        List<Storm> snapshot = simulation.field()
                            .storms();
                        for (Storm storm : snapshot) {
                            simulation.field()
                                .sample(storm.x(), storm.z());
                        }
                        simulation.field()
                            .intensityAt(i * 100.0D, -i * 100.0D);
                        simulation.field()
                            .size();
                        simulation.field()
                            .isEmpty();
                        simulation.events();
                        simulation.lightningStrikes();
                        simulation.timeSeconds();
                        simulation.lightningCount();
                        simulation.nextStormId();
                    }
                } catch (Throwable t) {
                    failures.add(t);
                }
            }
        };

        Thread mutatorThread = new Thread(mutator);
        Thread readerThread = new Thread(reader);
        mutatorThread.start();
        readerThread.start();
        start.countDown();
        mutatorThread.join();
        readerThread.join();

        List<String> messages = new ArrayList<String>();
        for (Throwable failure : failures) messages.add(String.valueOf(failure));
        assertTrue("concurrent access failed: " + messages, failures.isEmpty());

        // Final-state invariants: no mutation is in flight after both threads join, so the cap and the
        // snapshot must be stable and the sampled values bounded. No thread-timing assertions are made.
        assertTrue(
            "field size " + simulation.field()
                .size() + " exceeds cap 32",
            simulation.field()
                .size() <= 32);
        List<Storm> finalSnapshot = simulation.field()
            .storms();
        assertEquals(
            simulation.field()
                .size(),
            finalSnapshot.size());
        try {
            finalSnapshot.add(finalSnapshot.isEmpty() ? null : finalSnapshot.get(0));
            fail("final storms() snapshot must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            // Expected.
        }
        if (!finalSnapshot.isEmpty()) {
            // clear() on an empty unmodifiable list is a no-op in Java 8, so only assert it when non-empty.
            try {
                finalSnapshot.clear();
                fail("final storms() snapshot must be unmodifiable");
            } catch (UnsupportedOperationException expected) {
                // Expected.
            }
        }
        assertEquals(
            finalSnapshot.size(),
            simulation.field()
                .storms()
                .size());
        double intensity = simulation.field()
            .intensityAt(0.0D, 0.0D);
        assertTrue("intensityAt must be finite", Double.isFinite(intensity));
        assertTrue("intensityAt must be in [0, 1]", intensity >= 0.0D && intensity <= 1.0D);
        FieldSample sample = simulation.field()
            .sample(0.0D, 0.0D);
        assertTrue("sample intensity must be finite", Double.isFinite(sample.intensity));
        assertTrue("sample intensity must be in [0, 1]", sample.intensity >= 0.0D && sample.intensity <= 1.0D);
        assertTrue(
            "sample steering must be finite",
            Double.isFinite(sample.steeringXMps) && Double.isFinite(sample.steeringZMps));
    }

    @Test
    public void concurrentAtmosphericIterationWhileAdvancingDoesNotThrow() throws Exception {
        final AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(42L, new ConstantClimateSource(0.5D, 0.5D, 64.0D), CLIMATE, SIMULATION)
            .mode(ClimateMode.SIMULATION)
            .baseWind(new SinusoidalWindSource())
            .upperWind(null)
            .build();
        runtime.addAirMass(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -100.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        runtime.addAirMass(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 100.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        runtime.addPressureSystem(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 500.0D, -8.0D, 0.0D, 0.0D));
        runtime.addFront(new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D));
        assertTrue(runtime.spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D) != null);

        final Queue<Throwable> failures = new ConcurrentLinkedQueue<Throwable>();
        final CountDownLatch start = new CountDownLatch(1);

        Runnable mutator = new Runnable() {

            @Override
            public void run() {
                try {
                    start.await();
                    for (int i = 0; i < 20; i++) {
                        runtime.advance(1.0D);
                        runtime.explicitFronts()
                            .add(new Front(i * 10.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D));
                        runtime.coldPools()
                            .add(
                                new com.mrfuzzihead.fuzziweatherplus.climate.ColdPool(
                                    1000L + i,
                                    0.0D,
                                    0.0D,
                                    100.0D,
                                    -8.0D,
                                    0.1D,
                                    0.0D,
                                    0.0D,
                                    0.0D));
                        if (i % 5 == 4) runtime.coldPools()
                            .remove(1000L + i);
                    }
                } catch (Throwable t) {
                    failures.add(t);
                }
            }
        };

        Runnable reader = new Runnable() {

            @Override
            public void run() {
                try {
                    start.await();
                    for (int i = 0; i < 100; i++) {
                        for (Front front : runtime.derivedFronts()
                            .fronts()) assertTrue(front != null);
                        for (Front front : runtime.explicitFronts()
                            .fronts()) assertTrue(front != null);
                        for (PressureSystem system : runtime.pressureSystems()
                            .systems()) assertTrue(system != null);
                        for (com.mrfuzzihead.fuzziweatherplus.climate.ColdPool pool : runtime.coldPools()
                            .pools()) assertTrue(pool != null);
                        for (AirMass mass : runtime.airMasses()
                            .masses()) assertTrue(mass != null);
                        runtime.timeSeconds();
                        runtime.worldTimeTicks();
                        runtime.sample(0.0D, 0.0D);
                    }
                } catch (Throwable t) {
                    failures.add(t);
                }
            }
        };

        Thread mutatorThread = new Thread(mutator);
        Thread readerThread = new Thread(reader);
        mutatorThread.start();
        readerThread.start();
        start.countDown();
        mutatorThread.join(10000L);
        readerThread.join(10000L);
        assertTrue("mutator did not finish", !mutatorThread.isAlive());
        assertTrue("reader did not finish", !readerThread.isAlive());
        List<String> messages = new ArrayList<String>();
        for (Throwable failure : failures) messages.add(String.valueOf(failure));
        assertTrue("concurrent atmospheric iteration failed: " + messages, failures.isEmpty());
        assertTrue(Double.isFinite(runtime.timeSeconds()));
    }

    @Test
    public void synchronizedMutateAndReadCyclesProduceFiniteBoundedField() {
        // Mirrors ServerWeatherRuntime, whose tick/spawn/clear and accessors share one monitor: every
        // mutate/read cycle below runs under synchronized(simulation), and the reads must observe finite,
        // bounded state. Fixed iteration counts keep the test deterministic and short.
        final WeatherSimulation simulation = simulation(8);
        for (int cycle = 0; cycle < 20; cycle++) {
            synchronized (simulation) {
                simulation.spawnStorm(StormMode.SINGLE_CELL, (cycle % 4) * 1000.0D, (cycle % 3) * 1000.0D);
                simulation.tickSeconds(1.0D);
                assertTrue(
                    "field size exceeds cap",
                    simulation.field()
                        .size() <= 8);
                assertTrue(
                    "storm count must match snapshot",
                    simulation.field()
                        .storms()
                        .size()
                        == simulation.field()
                            .size());
                for (Storm storm : simulation.field()
                    .storms()) {
                    assertTrue("storm x must be finite", Double.isFinite(storm.x()));
                    assertTrue("storm z must be finite", Double.isFinite(storm.z()));
                    assertTrue(
                        "storm radius must be finite and non-negative",
                        Double.isFinite(storm.radiusMeters()) && storm.radiusMeters() >= 0.0D);
                    assertTrue(
                        "storm intensity must be in [0, 1]",
                        storm.intensity() >= 0.0D && storm.intensity() <= 1.0D);
                    assertTrue(
                        "storm moisture must be in [0, 1]",
                        storm.moisture() >= 0.0D && storm.moisture() <= 1.0D);
                    assertTrue(
                        "storm age must be finite and non-negative",
                        Double.isFinite(storm.ageSeconds()) && storm.ageSeconds() >= 0.0D);
                    assertTrue(
                        "storm lifetime must be finite and positive",
                        Double.isFinite(storm.lifetimeSeconds()) && storm.lifetimeSeconds() > 0.0D);
                    assertTrue(
                        "storm velocities must be finite",
                        Double.isFinite(storm.vxBlocksPerSecond()) && Double.isFinite(storm.vzBlocksPerSecond()));
                }
                for (int probe = 0; probe < 4; probe++) {
                    double x = probe * 500.0D;
                    double z = -probe * 500.0D;
                    double intensity = simulation.field()
                        .intensityAt(x, z);
                    assertTrue("intensityAt must be finite", Double.isFinite(intensity));
                    assertTrue("intensityAt must be in [0, 1]", intensity >= 0.0D && intensity <= 1.0D);
                    FieldSample sample = simulation.field()
                        .sample(x, z);
                    assertTrue(
                        "sample intensity must be in [0, 1]",
                        sample.intensity >= 0.0D && sample.intensity <= 1.0D);
                }
                assertTrue("simulated time must be finite", Double.isFinite(simulation.timeSeconds()));
                assertTrue("events snapshot must not be null", simulation.events() != null);
                if (cycle % 5 == 4) simulation.clear();
            }
        }
        synchronized (simulation) {
            assertTrue(
                "field size exceeds cap after cycles",
                simulation.field()
                    .size() <= 8);
            assertTrue("simulated time must be finite after cycles", Double.isFinite(simulation.timeSeconds()));
        }
    }
}
