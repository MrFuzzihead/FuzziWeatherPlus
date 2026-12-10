package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PressureJetWindSourceTest {

    @Test
    public void lowPressureStrengthensTheJetComponent() {
        PressureField pressure = new PressureField();
        pressure.add(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 200.0D, -20.0D, 0.0D, 0.0D));
        PressureWindSource surface = new PressureWindSource(pressure);
        PressureJetWindSource wind = new PressureJetWindSource(
            pressure,
            surface,
            new JetStreamWindSource(2.0D, 1.0D, 20.0D, 0.0D, 100.0D, 1000.0D, 4.0D),
            0.5D,
            1.0D,
            100.0D);

        double low = wind.windXMps(0.0D, 0.0D, 0.0D);
        double high = new PressureJetWindSource(
            pressure,
            surface,
            new JetStreamWindSource(2.0D, 1.0D, 20.0D, 0.0D, 100.0D, 1000.0D, 4.0D),
            0.5D,
            0.0D,
            100.0D).windXMps(0.0D, 0.0D, 0.0D);

        assertTrue(low > high);
    }

    @Test
    public void windIsCapped() {
        PressureField pressure = new PressureField();
        pressure.add(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 200.0D, -20.0D, 0.0D, 0.0D));
        PressureJetWindSource wind = new PressureJetWindSource(
            pressure,
            new SinusoidalWindSource(),
            new JetStreamWindSource(2.0D, 1.0D, 100.0D, 0.0D, 100.0D, 1000.0D, 4.0D),
            1.0D,
            2.0D,
            5.0D);

        assertTrue(Math.abs(wind.windXMps(0.0D, 0.0D, 0.0D)) <= 5.0D);
    }
}
