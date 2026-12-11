package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ColdPoolTest {

    @Test
    public void coldPoolFadesAtItsEdgeAndMoves() {
        ColdPool pool = new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.1D, 2.0D, 10.0D, 0.0D);

        AirMassSample center = pool.sample(0.0D, 0.0D);
        AirMassSample edge = pool.sample(100.0D, 0.0D);

        assertEquals(-8.0D, center.temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(0.0D, edge.influence, 0.0D);
        pool.advance(5.0D);
        assertTrue(pool.x() > 0.0D);
    }

    @Test
    public void influenceCanIgnoreTheOwningStorm() {
        ColdPoolField field = new ColdPoolField();
        field.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -4.0D, 0.0D, 0.0D, 0.0D, 0.0D));
        field.add(new ColdPool(2L, 50.0D, 0.0D, 100.0D, -8.0D, 0.0D, 0.0D, 0.0D, 0.0D));

        assertEquals(0.5D, field.influenceAt(0.0D, 0.0D, 1L), 1.0E-9D);
        assertEquals(1.0D, field.influenceAt(0.0D, 0.0D, 2L), 1.0E-9D);
    }

    @Test
    public void inflowCutoffWeightsUpwindPoolsMoreThanDownwindPools() {
        ColdPoolField upwind = new ColdPoolField();
        upwind.add(new ColdPool(1L, -50.0D, 0.0D, 100.0D, -8.0D, 0.0D, 0.0D, 0.0D, 0.0D));
        ColdPoolField downwind = new ColdPoolField();
        downwind.add(new ColdPool(1L, 50.0D, 0.0D, 100.0D, -8.0D, 0.0D, 0.0D, 0.0D, 0.0D));
        ColdPoolField sideOn = new ColdPoolField();
        sideOn.add(new ColdPool(1L, 0.0D, 50.0D, 100.0D, -8.0D, 0.0D, 0.0D, 0.0D, 0.0D));

        assertEquals(0.5D, upwind.inflowCutoffAt(0.0D, 0.0D, -1L, 1.0D, 0.0D), 1.0E-9D);
        assertEquals(0.0D, downwind.inflowCutoffAt(0.0D, 0.0D, -1L, 1.0D, 0.0D), 1.0E-9D);
        assertEquals(0.25D, sideOn.inflowCutoffAt(0.0D, 0.0D, -1L, 1.0D, 0.0D), 1.0E-9D);
    }

    @Test
    public void strongestColdPoolWins() {
        ColdPoolField field = new ColdPoolField();
        field.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -4.0D, 0.0D, 0.0D, 0.0D, 0.0D));
        field.add(new ColdPool(2L, 0.0D, 0.0D, 100.0D, -8.0D, 0.0D, 0.0D, 0.0D, 0.0D));

        assertEquals(-8.0D, field.sample(0.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
    }
}
