package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrontogenesisTest {

    @Test
    public void closerAirMassesProduceAStrongerFront() {
        AirMassField close = new AirMassField();
        close.add(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -100.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        close.add(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 100.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        AirMassField far = new AirMassField();
        far.add(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -300.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        far.add(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 300.0D, 0.0D, 100.0D, 0.0D, 0.0D));

        AirMassFrontField closeFront = new AirMassFrontField(close, 50.0D, 700.0D);
        AirMassFrontField farFront = new AirMassFrontField(far, 50.0D, 700.0D);

        assertTrue(
            closeFront.fronts()
                .fronts()
                .get(0)
                .strength()
                > farFront.fronts()
                    .fronts()
                    .get(0)
                    .strength());
    }
}
