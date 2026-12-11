package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InstabilityTest {

    @Test
    public void warmMoistLowPressureIsMoreUnstableThanColdDryHighPressure() {
        double unstable = Instability.instability01(30.0D, 0.9D, 990.0D);
        double stable = Instability.instability01(0.0D, 0.2D, 1030.0D);

        assertTrue(unstable > stable);
        assertEquals(0.0D, Instability.instability01(-100.0D, 0.0D, 1100.0D), 1.0E-9D);
        assertEquals(3000.0D, Instability.capeProxyJPerKg(1.0D), 1.0E-9D);
    }

    @Test
    public void frontalLiftRaisesInstability() {
        double withoutLift = Instability.instability01(10.0D, 0.5D, 1013.25D);
        double withLift = Instability.instability01(10.0D, 0.5D, 1013.25D, 1.0D);

        assertTrue(withLift > withoutLift);
        assertEquals(withoutLift + 0.25D, withLift, 1.0E-9D);
    }
}
