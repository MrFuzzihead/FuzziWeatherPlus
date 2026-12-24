package com.mrfuzzihead.fuzziweatherplus.weather.sim;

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
    public void weakOrDistantStormsDoNotProduceAShaft() {
        SyncedStorm weak = new SyncedStorm(1L, 0.0D, 0.0D, 300.0D, 0.02F);
        SyncedStorm distant = new SyncedStorm(2L, 900.0D, 0.0D, 300.0D, 0.8F);

        assertFalse(PrecipitationShaftGeometry.isVisible(weak, 0.0D, 0.0D));
        assertFalse(PrecipitationShaftGeometry.isVisible(distant, 0.0D, 0.0D));
        assertFalse(PrecipitationShaftGeometry.isVisible(null, 0.0D, 0.0D));
    }
}
