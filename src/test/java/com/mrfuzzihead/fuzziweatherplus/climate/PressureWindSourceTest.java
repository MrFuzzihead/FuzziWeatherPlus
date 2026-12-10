package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PressureWindSourceTest {

    @Test
    public void pressureGradientProducesAPerpendicularWind() {
        PressureField pressure = new PressureField();
        pressure.add(new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 200.0D, 20.0D, 0.0D, 0.0D));
        PressureWindSource wind = new PressureWindSource(pressure);

        double windZ = wind.windZMps(100.0D, 0.0D, 0.0D);

        assertTrue(Math.abs(windZ) > 0.0D);
        assertEquals(0.0D, wind.windXMps(100.0D, 0.0D, 0.0D), 1.0E-9D);
    }

    @Test
    public void highAndLowProduceOppositeCirculationSigns() {
        PressureField high = new PressureField();
        high.add(new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 200.0D, 20.0D, 0.0D, 0.0D));
        PressureField low = new PressureField();
        low.add(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 200.0D, -20.0D, 0.0D, 0.0D));

        double highZ = new PressureWindSource(high).windZMps(100.0D, 0.0D, 0.0D);
        double lowZ = new PressureWindSource(low).windZMps(100.0D, 0.0D, 0.0D);

        assertTrue(highZ * lowZ < 0.0D);
    }

    @Test
    public void maximumWindIsCapped() {
        PressureField pressure = new PressureField();
        pressure.add(new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 1000.0D, 100.0D, 0.0D, 0.0D));
        PressureWindSource wind = new PressureWindSource(pressure, null, 16.0D, 1.0E-6D, 1.0D, 5.0D);

        assertTrue(Math.abs(wind.windZMps(100.0D, 0.0D, 0.0D)) <= 5.0D);
    }
}
