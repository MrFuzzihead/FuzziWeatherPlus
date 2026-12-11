package com.mrfuzzihead.fuzziweatherplus.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import net.minecraft.world.World;

import org.junit.After;
import org.junit.Test;

/**
 * Unit tests for the per-thread tick-position stack. These do not need a game.
 */
public class WeatherContextTest {

    @After
    public void clearContext() {
        WeatherContext.clear();
    }

    @Test
    public void pushAndPop() {
        World world = mock(World.class);
        assertFalse(WeatherContext.isPositioned(world));

        WeatherContext.push(world, 1.0D, 2.0D, 3.0D);
        assertTrue(WeatherContext.isPositioned(world));
        assertEquals(0.0F, WeatherContext.intensityAtCurrent(world), 0.0F);

        WeatherContext.pop();
        assertFalse(WeatherContext.isPositioned(world));
    }

    @Test
    public void nestedContextsRestoreTheParent() {
        World worldA = mock(World.class);
        World worldB = mock(World.class);

        WeatherContext.push(worldA, 1.0D, 2.0D, 3.0D);
        WeatherContext.push(worldB, 4.0D, 5.0D, 6.0D);
        assertFalse(WeatherContext.isPositioned(worldA));
        assertTrue(WeatherContext.isPositioned(worldB));

        WeatherContext.pop();
        assertTrue(WeatherContext.isPositioned(worldA));
        assertFalse(WeatherContext.isPositioned(worldB));

        WeatherContext.pop();
        assertFalse(WeatherContext.isPositioned(worldA));
    }

    @Test
    public void wrongWorldIsNotPositioned() {
        World worldA = mock(World.class);
        World worldB = mock(World.class);
        WeatherContext.push(worldA, 1.0D, 2.0D, 3.0D);

        assertTrue(WeatherContext.isPositioned(worldA));
        assertFalse(WeatherContext.isPositioned(worldB));
    }

    @Test
    public void nullWorldIsIgnored() {
        WeatherContext.push(null, 1.0D, 2.0D, 3.0D);
        WeatherContext.pop();
        WeatherContext.pop();
    }

    @Test
    public void contextIsClearedAfterSimulatedException() {
        World world = mock(World.class);
        try {
            WeatherContext.push(world, 1.0D, 2.0D, 3.0D);
            throw new IllegalStateException("boom");
        } catch (IllegalStateException expected) {
            // The mixin's finally block is what performs this pop.
            WeatherContext.pop();
        }

        assertFalse(WeatherContext.isPositioned(world));
    }
}
