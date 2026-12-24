package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ColdPoolDynamicsTest {

    @Test
    public void precipitationAndDowndraftBuildADeeperFasterColdPool() {
        ColdPool weak = new ColdPool(1L, 0.0D, 0.0D, 100.0D, -2.0D, 0.05D, 1.0D, 0.0D, 0.0D);
        ColdPool strong = new ColdPool(2L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D);
        for (int i = 0; i < 300; i++) {
            weak.updateDynamics(1.0D, 0.05D, 0.05D, 0.7D);
            strong.updateDynamics(1.0D, 0.9D, 0.8D, 0.3D);
        }

        assertTrue(strong.depthMeters() > weak.depthMeters());
        assertTrue(strong.leadingEdgeMps() > weak.leadingEdgeMps());
        assertTrue(strong.strength01() > weak.strength01());
        assertTrue(strong.closureIsFinite());
    }

    @Test
    public void poolDecaysWhenPrecipitationStops() {
        ColdPool pool = new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D);
        for (int i = 0; i < 300; i++) pool.updateDynamics(1.0D, 0.9D, 0.8D, 0.3D);
        double peakDepth = pool.depthMeters();
        for (int i = 0; i < 900; i++) pool.updateDynamics(1.0D, 0.0D, 0.0D, 0.7D);

        assertTrue(pool.depthMeters() < peakDepth);
        assertTrue(pool.depthMeters() >= 0.0D);
    }
}
