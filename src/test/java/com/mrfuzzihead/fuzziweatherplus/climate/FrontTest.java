package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrontTest {

    @Test
    public void frontTransitionsFromWarmToColdAcrossItsWidth() {
        Front front = new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, -0.2D, 8.0D, 0.0D, 0.0D);

        assertEquals(0.0D, front.sample(0.0D, -100.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(-5.0D, front.sample(0.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(-10.0D, front.sample(0.0D, 100.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertTrue(front.sample(0.0D, 100.0D).humidityOffset < 0.0D);
    }

    @Test
    public void frontsMoveAndCombineAdditively() {
        Front first = new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -4.0D, 0.0D, 0.0D, 10.0D, 0.0D);
        Front second = new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -6.0D, 0.0D, 0.0D, 0.0D, 0.0D);
        FrontField field = new FrontField();
        field.add(first);
        field.add(second);

        assertEquals(-10.0D, field.sample(0.0D, 100.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
        field.advance(5.0D);
        assertEquals(50.0D, first.x(), 1.0E-9D);
    }
}
