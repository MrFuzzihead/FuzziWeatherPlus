package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class StormFootprintGeometryTest {

    @Test
    public void outlineMatchesTheStormDistanceFunction() {
        for (StormMode mode : new StormMode[] { StormMode.SINGLE_CELL, StormMode.SQUALL_LINE, StormMode.BOW_ECHO,
            StormMode.MCS }) {
            SyncedStorm storm = storm(mode, 0.8F);
            List<StormFootprintGeometry.Point> outline = StormFootprintGeometry.outline(storm);
            assertEquals(StormFootprintGeometry.DEFAULT_SEGMENTS, outline.size());
            for (StormFootprintGeometry.Point point : outline) {
                assertEquals(mode + " outline radius", storm.radius, storm.distanceTo(point.x, point.z), 1.0E-6D);
            }
        }
    }

    @Test
    public void elongatedOutlineIsLineShaped() {
        SyncedStorm single = storm(StormMode.SINGLE_CELL, 0.0F);
        SyncedStorm squall = storm(StormMode.SQUALL_LINE, 0.0F);

        double singleExtent = extentX(StormFootprintGeometry.outline(single));
        double squallExtent = extentX(StormFootprintGeometry.outline(squall));
        assertTrue("squall footprint is longer along the line", squallExtent > singleExtent * 2.0D);
    }

    @Test
    public void bowOutlineShiftsForwardOnTheApex() {
        SyncedStorm flat = storm(StormMode.BOW_ECHO, 0.0F);
        SyncedStorm bowed = storm(StormMode.BOW_ECHO, 1.0F);

        List<StormFootprintGeometry.Point> flatPoints = StormFootprintGeometry.outline(flat);
        List<StormFootprintGeometry.Point> bowedPoints = StormFootprintGeometry.outline(bowed);
        double flatAvgZ = averageZ(flatPoints);
        double bowedAvgZ = averageZ(bowedPoints);
        assertTrue("bow apex shifts toward -Z for orientation 0", bowedAvgZ < flatAvgZ - 10.0D);
    }

    @Test
    public void invalidStormsProduceNoOutline() {
        assertTrue(
            StormFootprintGeometry.outline(null)
                .isEmpty());
        assertTrue(
            StormFootprintGeometry.outline(new SyncedStorm(1L, 0.0D, 0.0D, 0.0D, 0.5F))
                .isEmpty());
        assertTrue(
            StormFootprintGeometry.outline(new SyncedStorm(1L, Double.NaN, 0.0D, 100.0D, 0.5F))
                .isEmpty());
    }

    private static SyncedStorm storm(StormMode mode, float bowApex) {
        return new SyncedStorm(
            1L,
            0.0D,
            0.0D,
            100.0D,
            0.8F,
            PrecipitationType.RAIN,
            mode,
            0.0F,
            mode == StormMode.SINGLE_CELL ? 1.0F : 2.6F,
            0.0F,
            LifecycleStage.MATURE,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            true,
            0.8F,
            bowApex,
            0.2F,
            0.0D,
            0.0D);
    }

    private static double extentX(List<StormFootprintGeometry.Point> points) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (StormFootprintGeometry.Point point : points) {
            min = Math.min(min, point.x);
            max = Math.max(max, point.x);
        }
        return max - min;
    }

    private static double averageZ(List<StormFootprintGeometry.Point> points) {
        double sum = 0.0D;
        for (StormFootprintGeometry.Point point : points) {
            sum += point.z;
        }
        return sum / points.size();
    }
}
