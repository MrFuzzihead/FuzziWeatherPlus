package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AirMassWindTest {

    @Test
    public void airMassesAndFrontsCanBeAdvectedByWind() {
        WindSource wind = new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 10.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
        AirMass mass = new AirMass(1L, AirMassType.POLAR_MARITIME, 0.0D, 0.0D, 100.0D, 0.0D, 0.0D);
        Front front = new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D);

        mass.advance(5.0D, wind, 0.1D);
        front.advance(5.0D, wind, 0.1D);

        assertTrue(mass.x() > 0.0D);
        assertTrue(front.x() > 0.0D);
    }
}
