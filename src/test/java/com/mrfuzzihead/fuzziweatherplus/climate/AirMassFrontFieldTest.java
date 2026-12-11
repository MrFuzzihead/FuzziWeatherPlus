package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AirMassFrontFieldTest {

    @Test
    public void nearbyColdAndWarmMassesCreateACrossFront() {
        AirMassField masses = new AirMassField();
        masses.add(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -100.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        masses.add(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 100.0D, 0.0D, 100.0D, 0.0D, 0.0D));
        AirMassFrontField field = new AirMassFrontField(masses, 50.0D, 500.0D);

        assertEquals(
            1,
            field.fronts()
                .fronts()
                .size());
        FrontSample coldSide = field.sample(-100.0D, 0.0D, 0.0D);
        FrontSample warmSide = field.sample(100.0D, 0.0D, 0.0D);

        assertTrue(coldSide.temperatureOffsetCelsius < 0.0D);
        assertEquals(0.0D, warmSide.temperatureOffsetCelsius, 1.0E-9D);
        assertTrue(
            field.fronts()
                .fronts()
                .get(0)
                .halfLengthMeters() > 0.0D);
        assertEquals(0.0D, field.sample(0.0D, 200.0D, 0.0D).temperatureOffsetCelsius, 0.0D);
    }

    @Test
    public void derivedFrontHasAStableLifecycleAndExpiresAfterSeparation() {
        AirMassField masses = new AirMassField();
        masses.add(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -100.0D, 0.0D, 100.0D, -2.0D, 0.0D));
        masses.add(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 100.0D, 0.0D, 100.0D, 2.0D, 0.0D));
        AirMassFrontField field = new AirMassFrontField(masses, 50.0D, 700.0D, 1200.0D, 120.0D, 0.02D, 30.0D);

        assertEquals(1, field.trackedCount());
        double initialStrength = field.fronts()
            .fronts()
            .get(0)
            .strength();
        field.advance(100.0D, new SinusoidalWindSource(), 0.0D);

        assertTrue(
            field.fronts()
                .fronts()
                .get(0)
                .strength() < initialStrength);
        field.advance(100.0D, new SinusoidalWindSource(), 0.0D);

        assertEquals(0, field.trackedCount());
        assertTrue(
            field.fronts()
                .fronts()
                .isEmpty());
    }

    @Test
    public void distantMassesDoNotCreateAFront() {
        AirMassField masses = new AirMassField();
        masses.add(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -1000.0D, 0.0D, 50.0D, 0.0D, 0.0D));
        masses.add(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 1000.0D, 0.0D, 50.0D, 0.0D, 0.0D));
        AirMassFrontField field = new AirMassFrontField(masses, 50.0D, 500.0D);

        assertTrue(
            field.fronts()
                .fronts()
                .isEmpty());
        assertFalse(field.sample(0.0D, 0.0D, 0.0D).temperatureOffsetCelsius != 0.0D);
    }
}
