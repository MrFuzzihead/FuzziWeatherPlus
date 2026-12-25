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

/**
 * Guards the M6.1 concurrency fix: the server thread samples {@link WeatherField#intensityAt} while a
 * worker thread spawns, ticks and clears storms. A snapshot returned by {@link WeatherField#storms()} must
 * never be mutated by a later add, remove or clear.
 */
public class WeatherFieldConcurrencyTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);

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
    }
}
