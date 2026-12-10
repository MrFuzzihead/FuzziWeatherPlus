package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PressureFieldTest {

    @Test
    public void highAndLowPressureHaveOppositeSigns() {
        PressureSystem high = new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 100.0D, 10.0D, 0.0D, 0.0D);
        PressureSystem low = new PressureSystem(2L, PressureKind.LOW, 0.0D, 0.0D, 100.0D, -10.0D, 0.0D, 0.0D);

        assertTrue(high.pressureOffsetHpa(0.0D, 0.0D) > 0.0D);
        assertTrue(low.pressureOffsetHpa(0.0D, 0.0D) < 0.0D);
        assertEquals(0.0D, high.pressureOffsetHpa(100.0D, 0.0D), 0.0D);
    }

    @Test
    public void pressureSystemsMoveAndCombine() {
        PressureField field = new PressureField();
        field.add(new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 100.0D, 1.0D, 10.0D, 0.0D));
        field.add(new PressureSystem(2L, PressureKind.LOW, 0.0D, 0.0D, 100.0D, -1.0D, 0.0D, 0.0D));

        assertEquals(0.0D, field.pressureOffsetHpa(0.0D, 0.0D, 0.0D), 1.0E-9D);
        field.advance(5.0D);
        assertEquals(
            50.0D,
            field.systems()
                .get(0)
                .x(),
            1.0E-9D);
    }
}
