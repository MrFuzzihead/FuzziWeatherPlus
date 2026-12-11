package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LayeredWindSourceTest {

    @Test
    public void blendMovesFromSurfaceToUpperWind() {
        WindSource surface = constant(2.0D, 0.0D);
        WindSource upper = constant(20.0D, 10.0D);
        LayeredWindSource wind = new LayeredWindSource(surface, upper, 0.5D);

        assertEquals(11.0D, wind.windXMps(0.0D, 0.0D, 0.0D), 1.0E-9D);
        assertEquals(5.0D, wind.windZMps(0.0D, 0.0D, 0.0D), 1.0E-9D);
    }

    private static WindSource constant(double x, double z) {
        return new WindSource() {

            @Override
            public double windXMps(double sampleX, double sampleZ, double timeSeconds) {
                return x;
            }

            @Override
            public double windZMps(double sampleX, double sampleZ, double timeSeconds) {
                return z;
            }
        };
    }
}
