package com.mrfuzzihead.fuzziweatherplus.weather;

import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import net.minecraft.world.World;

import org.junit.Test;

/**
 * Coarse performance guard for the hot context path.
 *
 * <p>
 * This is deliberately a smoke test, not a benchmark: it catches accidental allocation, synchronization
 * or exception-driven work in push/pop, while staying far enough under the budget to run on slow CI.
 * In-game tick percentiles are measured separately by {@code PerfProbe} in the game-test suite.
 * </p>
 */
public class PerformanceSmokeTest {

    @Test
    public void contextPushPopStaysCheap() {
        World world = mock(World.class);
        WeatherContext.clear();
        long start = System.nanoTime();
        for (int i = 0; i < 2_000_000; i++) {
            WeatherContext.push(world, i, 64.0D, i);
            WeatherContext.pop();
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        WeatherContext.clear();
        assertTrue("2M push/pop took " + elapsedMs + "ms", elapsedMs < 5000L);
    }
}
