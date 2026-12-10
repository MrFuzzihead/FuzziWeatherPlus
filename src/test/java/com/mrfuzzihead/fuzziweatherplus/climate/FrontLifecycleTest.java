package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrontLifecycleTest {

    @Test
    public void frontStrengthDecaysAndExpires() {
        FrontField field = new FrontField();
        field.add(new Front(0.0D, 0.0D, 1.0D, 0.0D, 50.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D, 0.1D, 100.0D));

        field.advance(5.0D);

        assertEquals(
            0.5D,
            field.fronts()
                .get(0)
                .strength(),
            1.0E-9D);
        assertTrue(
            field.fronts()
                .get(0)
                .isAlive());

        field.advance(100.0D);

        assertTrue(
            field.fronts()
                .isEmpty());
        assertEquals(0.0D, field.sample(0.0D, 50.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
    }
}
