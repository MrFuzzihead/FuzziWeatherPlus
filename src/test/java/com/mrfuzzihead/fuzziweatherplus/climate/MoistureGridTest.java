package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MoistureGridTest {

    @Test
    public void uniformFieldStartsAtTheConfiguredHumidity() {
        MoistureGrid grid = new MoistureGrid(0.0D, 0.0D, 8, 8, 16.0D, 0.5D);
        assertEquals(0.5D, grid.sample(64.0D, 64.0D), 1.0E-9D);
    }

    @Test
    public void sourceRelaxesTowardItsTarget() {
        MoistureSource source = new MoistureSource() {

            @Override
            public double moistureTargetAt(double x, double z, double timeSeconds) {
                return 1.0D;
            }
        };
        MoistureGrid grid = new MoistureGrid(0.0D, 0.0D, 8, 8, 16.0D, 0.0D, source, 5.0D, 600.0D);
        grid.advance(600.0D, new SinusoidalWindSource());

        assertTrue(grid.sample(64.0D, 64.0D) > 0.5D);
    }

    @Test
    public void consumptionRemovesMoistureAndStaysBounded() {
        MoistureGrid grid = new MoistureGrid(0.0D, 0.0D, 8, 8, 16.0D, 0.8D);

        grid.consume(72.0D, 72.0D, 0.3D);
        assertEquals(0.5D, grid.sample(72.0D, 72.0D), 1.0E-9D);

        grid.consume(72.0D, 72.0D, 10.0D);
        assertEquals(0.0D, grid.sample(72.0D, 72.0D), 1.0E-9D);
        grid.consume(10000.0D, 10000.0D, 0.5D);
        grid.consume(72.0D, 72.0D, Double.NaN);
        assertEquals(0.0D, grid.sample(72.0D, 72.0D), 1.0E-9D);
    }

    @Test
    public void advectionMovesAHumidityPatchDownwind() {
        MoistureGrid grid = new MoistureGrid(0.0D, 0.0D, 32, 8, 16.0D, 0.0D);
        grid.set(136.0D, 72.0D, 1.0D);
        assertEquals(1.0D, grid.sample(136.0D, 72.0D), 1.0E-9D);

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
        grid.advance(10.0D, wind);

        assertTrue(grid.sample(236.0D, 72.0D) > 0.5D);
        assertTrue(grid.sample(136.0D, 72.0D) < 0.5D);
    }
}
