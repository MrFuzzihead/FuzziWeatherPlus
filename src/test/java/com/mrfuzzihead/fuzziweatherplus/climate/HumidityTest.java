package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HumidityTest {

    @Test
    public void saturationVapourPressureIsAbout23HpaAt20C() {
        double saturation = Humidity.saturationVapourPressureHpa(20.0D);
        assertTrue(saturation > 23.0D && saturation < 23.5D);
    }

    @Test
    public void vapourPressureAndMixingRatioTrackRelativeHumidity() {
        double dry = Humidity.vapourPressureHpa(20.0D, 0.0D);
        double wet = Humidity.vapourPressureHpa(20.0D, 1.0D);
        double mixing = Humidity.mixingRatioGPerKg(20.0D, 0.5D, 1013.25D);

        assertEquals(0.0D, dry, 1.0E-9D);
        assertTrue(wet > dry);
        assertTrue(mixing > 5.0D && mixing < 20.0D);
    }

    @Test
    public void sampleExposesVapourAndMixingRatio() {
        ClimateSample sample = new ClimateSample(20.0D, 0.5D, 0.5D, 64.0D);
        assertTrue(sample.vapourPressureHpa > 10.0D);
        assertTrue(sample.mixingRatioGPerKg > 5.0D);
    }
}
