package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class SnowPlacementPlannerTest {

    @Test
    public void sameArgumentsProduceRepeatableColumns() {
        List<SnowPlacementPlanner.Column> first = SnowPlacementPlanner.candidates(0.0D, 0.0D, 16, 12345L, 20);
        List<SnowPlacementPlanner.Column> second = SnowPlacementPlanner.candidates(0.0D, 0.0D, 16, 12345L, 20);

        assertEquals(first, second);
        assertEquals(20, first.size());
    }

    @Test
    public void differentSeedsProduceDifferentColumns() {
        List<SnowPlacementPlanner.Column> first = SnowPlacementPlanner.candidates(100.0D, -50.0D, 20, 1L, 16);
        List<SnowPlacementPlanner.Column> second = SnowPlacementPlanner.candidates(100.0D, -50.0D, 20, 2L, 16);

        assertNotEquals(first, second);
    }

    @Test
    public void columnsAreUniqueAndWithinRadius() {
        double cx = 12.0D;
        double cz = -7.0D;
        int radius = 18;
        List<SnowPlacementPlanner.Column> columns = SnowPlacementPlanner.candidates(cx, cz, radius, 987654321L, 64);

        assertEquals(64, columns.size());
        Set<SnowPlacementPlanner.Column> unique = new HashSet<SnowPlacementPlanner.Column>(columns);
        assertEquals(columns.size(), unique.size());
        for (SnowPlacementPlanner.Column column : columns) {
            double dx = column.x - cx;
            double dz = column.z - cz;
            assertTrue(dx * dx + dz * dz <= (double) radius * radius);
        }
    }

    @Test
    public void countAndRadiusAreClamped() {
        assertTrue(
            SnowPlacementPlanner.candidates(0.0D, 0.0D, 10, 5L, 0)
                .isEmpty());
        assertTrue(
            SnowPlacementPlanner.candidates(0.0D, 0.0D, 10, 5L, -3)
                .isEmpty());

        List<SnowPlacementPlanner.Column> many = SnowPlacementPlanner.candidates(0.0D, 0.0D, 10, 5L, 500);
        assertTrue(many.size() <= SnowPlacementPlanner.MAX_COUNT);

        List<SnowPlacementPlanner.Column> hugeRadius = SnowPlacementPlanner.candidates(0.0D, 0.0D, 500, 5L, 64);
        assertEquals(64, hugeRadius.size());
        for (SnowPlacementPlanner.Column column : hugeRadius) {
            double dx = column.x;
            double dz = column.z;
            assertTrue(dx * dx + dz * dz <= (double) SnowPlacementPlanner.MAX_RADIUS * SnowPlacementPlanner.MAX_RADIUS);
        }
    }

    @Test
    public void zeroRadiusReturnsCenterColumnOnce() {
        List<SnowPlacementPlanner.Column> columns = SnowPlacementPlanner.candidates(5.0D, -3.0D, 0, 42L, 4);

        assertEquals(1, columns.size());
        assertEquals(5, columns.get(0).x);
        assertEquals(-3, columns.get(0).z);
    }

    @Test
    public void negativeRadiusClampsToZero() {
        List<SnowPlacementPlanner.Column> columns = SnowPlacementPlanner.candidates(0.0D, 0.0D, -10, 42L, 2);

        assertEquals(1, columns.size());
        assertEquals(0, columns.get(0).x);
        assertEquals(0, columns.get(0).z);
    }
}
