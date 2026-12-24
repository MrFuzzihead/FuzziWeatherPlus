package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PrecipitationShaftGeometryTest {

    @Test
    public void strongNearbyStormProducesAVisibleBoundedShaft() {
        SyncedStorm storm = new SyncedStorm(1L, 0.0D, 0.0D, 300.0D, 0.8F);

        assertTrue(PrecipitationShaftGeometry.isVisible(storm, 450.0D, 0.0D));
        assertFalse(
            "inside the storm uses local precipitation, not a distant shaft",
            PrecipitationShaftGeometry.isVisible(storm, 100.0D, 0.0D));
        double width = PrecipitationShaftGeometry.width(storm);
        assertTrue(width >= 6.0D && width <= 80.0D);
        assertTrue(PrecipitationShaftGeometry.alpha(storm, 100.0D) > 0.0D);
        assertTrue(PrecipitationShaftGeometry.alpha(storm, 100.0D) > PrecipitationShaftGeometry.alpha(storm, 600.0D));
        assertTrue(PrecipitationShaftGeometry.cloudBaseY(64.0D) >= 80.0D);
    }

    @Test
    public void organizedStormsDistributeShaftsAcrossTheirFootprint() {
        SyncedStorm single = new SyncedStorm(1L, 0.0D, 0.0D, 200.0D, 0.8F);
        SyncedStorm squall = new SyncedStorm(
            2L,
            0.0D,
            0.0D,
            200.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.SQUALL_LINE,
            0.0F,
            2.6F,
            0.0F);
        SyncedStorm bow = new SyncedStorm(
            3L,
            0.0D,
            0.0D,
            200.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.BOW_ECHO,
            0.0F,
            2.6F,
            0.0F,
            LifecycleStage.MATURE,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            true,
            0.8F,
            1.0F,
            0.2F,
            0.0D,
            0.0D);
        SyncedStorm mcs = new SyncedStorm(
            4L,
            0.0D,
            0.0D,
            200.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.MCS,
            0.0F,
            2.6F,
            0.0F);

        assertEquals(
            1,
            PrecipitationShaftGeometry.shaftsFor(single)
                .size());
        assertEquals(
            4,
            PrecipitationShaftGeometry.shaftsFor(squall)
                .size());
        assertEquals(
            4,
            PrecipitationShaftGeometry.shaftsFor(bow)
                .size());
        assertEquals(
            5,
            PrecipitationShaftGeometry.shaftsFor(mcs)
                .size());

        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        for (PrecipitationShaftGeometry.Shaft shaft : PrecipitationShaftGeometry.shaftsFor(squall)) {
            minX = Math.min(minX, shaft.x);
            maxX = Math.max(maxX, shaft.x);
            assertTrue(shaft.width >= 6.0D && shaft.width <= 80.0D);
        }
        assertTrue("squall shafts form a line across X", maxX - minX > 0.0D);
        assertTrue(
            PrecipitationShaftGeometry.shaftsFor(bow)
                .get(0).z < 0.0D);
    }

    @Test
    public void weakOrDistantStormsDoNotProduceAShaft() {
        SyncedStorm weak = new SyncedStorm(1L, 0.0D, 0.0D, 300.0D, 0.02F);
        SyncedStorm distant = new SyncedStorm(2L, 900.0D, 0.0D, 300.0D, 0.8F);

        assertFalse(PrecipitationShaftGeometry.isVisible(weak, 0.0D, 0.0D));
        assertFalse(PrecipitationShaftGeometry.isVisible(distant, 0.0D, 0.0D));
        assertFalse(PrecipitationShaftGeometry.isVisible(null, 0.0D, 0.0D));
    }
}
