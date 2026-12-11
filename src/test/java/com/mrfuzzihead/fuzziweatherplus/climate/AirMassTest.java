package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AirMassTest {

    @Test
    public void airMassUsesTypeOffsetsAndFadesAtTheEdge() {
        AirMass mass = new AirMass(1L, AirMassType.POLAR_CONTINENTAL, 0.0D, 0.0D, 100.0D, 0.0D, 0.0D);

        AirMassSample center = mass.sample(0.0D, 0.0D);
        AirMassSample edge = mass.sample(100.0D, 0.0D);

        assertEquals(AirMassType.POLAR_CONTINENTAL.temperatureOffsetCelsius, center.temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(1.0D, center.influence, 1.0E-9D);
        assertEquals(0.0D, edge.influence, 1.0E-9D);
    }

    @Test
    public void fieldChoosesTheStrongestAirMassAndMoves() {
        AirMassField field = new AirMassField();
        field.add(new AirMass(1L, AirMassType.POLAR_MARITIME, 0.0D, 0.0D, 100.0D, 10.0D, 0.0D));
        field.add(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 500.0D, 0.0D, 100.0D, 0.0D, 0.0D));

        assertTrue(field.sample(0.0D, 0.0D, 0.0D).humidityOffset > 0.0D);
        field.advance(5.0D);
        assertEquals(
            50.0D,
            field.masses()
                .get(0)
                .x(),
            1.0E-9D);
        assertEquals(
            AirMassType.TROPICAL_MARITIME.temperatureOffsetCelsius,
            field.sample(500.0D, 0.0D, 0.0D).temperatureOffsetCelsius,
            1.0E-9D);
    }
}
