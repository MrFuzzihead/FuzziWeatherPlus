package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WarningThrottleTest {

    @Test
    public void warningThrottleUsesIndependentKeysAndCooldown() {
        WarningThrottle throttle = new WarningThrottle();

        assertTrue(throttle.shouldTrigger("siren:0", 100L, 20L));
        assertFalse(throttle.shouldTrigger("siren:0", 110L, 20L));
        assertTrue(throttle.shouldTrigger("siren:0", 120L, 20L));
        assertTrue(throttle.shouldTrigger("siren:1", 110L, 20L));
        assertFalse(throttle.shouldTrigger(null, 200L, 20L));
        assertFalse(throttle.shouldTrigger("bad", 200L, -1L));
        assertTrue(throttle.size() >= 2);
        throttle.clear();
        assertTrue(throttle.size() == 0);
    }
}
