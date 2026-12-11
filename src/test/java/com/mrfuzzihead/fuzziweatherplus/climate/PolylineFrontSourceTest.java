package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PolylineFrontSourceTest {

    @Test
    public void finiteFrontStopsBeyondItsEndpoints() {
        Front front = new Front(
            0.0D,
            0.0D,
            1.0D,
            0.0D,
            50.0D,
            0.0D,
            -10.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            1.0D,
            0.0D,
            Double.POSITIVE_INFINITY,
            FrontKind.COLD,
            50.0D);

        assertEquals(-10.0D, front.sample(0.0D, 100.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(0.0D, front.sample(51.0D, 100.0D).temperatureOffsetCelsius, 0.0D);
        assertEquals(0.0D, front.sample(-51.0D, 100.0D).temperatureOffsetCelsius, 0.0D);
    }

    @Test
    public void arcBuildsAFrontChainThatSamplesOnTheCurve() {
        PolylineFrontSource arc = PolylineFrontSource.arc(
            0.0D,
            0.0D,
            100.0D,
            -Math.PI / 4.0D,
            Math.PI / 4.0D,
            8,
            20.0D,
            0.0D,
            -10.0D,
            -0.2D,
            4.0D,
            1.0D,
            FrontKind.COLD);

        assertEquals(
            8,
            arc.segments()
                .size());
        assertTrue(arc.sample(100.0D, 0.0D, 0.0D).temperatureOffsetCelsius < -5.0D);
        assertTrue(arc.sample(100.0D, 0.0D, 0.0D).lift01 > 0.0D);
        assertEquals(0.0D, arc.sample(0.0D, 500.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(0.0D, arc.sample(200.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
    }
}
