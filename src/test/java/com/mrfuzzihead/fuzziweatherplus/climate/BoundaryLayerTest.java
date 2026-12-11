package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BoundaryLayerTest {

    private static final BoundaryLayer LAYER = new BoundaryLayer(4.0D, 2.0D, 0.2D, 0.2D, 0.5D, 0.1D, 64.0D);

    @Test
    public void noneIsAnIdentity() {
        BoundaryLayerSample sample = BoundaryLayer.none()
            .sample(10.0D, 0.5D, 3.0D, -4.0D, 0.25D, 64.0D);

        assertEquals(10.0D, sample.temperatureCelsius, 0.0D);
        assertEquals(0.5D, sample.relativeHumidity, 0.0D);
        assertEquals(3.0D, sample.windXMps, 0.0D);
        assertEquals(-4.0D, sample.windZMps, 0.0D);
    }

    @Test
    public void dayHeatingAndNightCoolingFollowTheSun() {
        assertEquals(14.0D, LAYER.sample(10.0D, 0.5D, 0.0D, 0.0D, 0.25D, 64.0D).temperatureCelsius, 1.0E-9D);
        assertEquals(8.0D, LAYER.sample(10.0D, 0.5D, 0.0D, 0.0D, 0.75D, 64.0D).temperatureCelsius, 1.0E-9D);
    }

    @Test
    public void frictionAndExposureChangeWind() {
        BoundaryLayerSample low = LAYER.sample(10.0D, 0.5D, 10.0D, 5.0D, 0.25D, 64.0D);
        BoundaryLayerSample high = LAYER.sample(10.0D, 0.5D, 10.0D, 5.0D, 0.25D, 1064.0D);

        assertEquals(8.0D, low.windXMps, 1.0E-9D);
        assertEquals(13.0D, high.windXMps, 1.0E-9D);
        assertEquals(6.5D, high.windZMps, 1.0E-9D);
    }

    @Test
    public void exposedHighGroundIsDrier() {
        BoundaryLayerSample high = LAYER.sample(10.0D, 0.5D, 0.0D, 0.0D, 0.25D, 1064.0D);
        assertEquals(0.4D, high.relativeHumidity, 1.0E-9D);
    }
}
