package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ColdPoolFrontSourceTest {

    @Test
    public void gustFrontIsAThinRingAtThePoolEdge() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D));
        ColdPoolFrontSource source = new ColdPoolFrontSource(pools, 40.0D);

        assertEquals(0.0D, source.sample(0.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 0.0D);
        assertEquals(0.0D, source.sample(70.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 0.0D);
        assertEquals(-2.8D, source.sample(100.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(0.0D, source.sample(121.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 0.0D);
        assertTrue(source.sample(100.0D, 0.0D, 0.0D).windXMps > 0.0D);
        assertTrue(source.sample(-100.0D, 0.0D, 0.0D).windXMps < 0.0D);
    }

    @Test
    public void frontTuningControlsTheGustFrontSource() {
        ClimateTuning.Front tuning = new ClimateTuning.Front(
            50.0D,
            700.0D,
            100.0D,
            40.0D,
            0.5D,
            0.0D,
            1.0D,
            0.8D,
            12.0D);
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D));
        ColdPoolFrontSource source = new ColdPoolFrontSource(pools, tuning);

        assertEquals(40.0D, source.widthMeters(), 0.0D);
        assertEquals(-4.0D, source.sample(100.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(0.0D, source.sample(100.0D, 0.0D, 0.0D).humidityOffset, 1.0E-9D);
        assertEquals(0.8D, source.sample(100.0D, 0.0D, 0.0D).lift01, 1.0E-9D);
    }

    @Test
    public void emptyFieldHasNoGustFront() {
        ColdPoolFrontSource source = new ColdPoolFrontSource(new ColdPoolField());
        assertEquals(0.0D, source.sample(0.0D, 0.0D, 0.0D).temperatureOffsetCelsius, 0.0D);
    }

    @Test
    public void strongestEdgeWinsWhenPoolsOverlap() {
        ColdPoolField pools = new ColdPoolField();
        pools.add(new ColdPool(1L, 0.0D, 0.0D, 100.0D, -4.0D, 0.1D, 1.0D, 0.0D, 0.0D));
        pools.add(new ColdPool(2L, 20.0D, 0.0D, 81.0D, -8.0D, 0.2D, 2.0D, 0.0D, 0.0D));
        ColdPoolFrontSource source = new ColdPoolFrontSource(pools, 40.0D);

        FrontSample sample = source.sample(101.0D, 0.0D, 0.0D);
        assertTrue(sample.temperatureOffsetCelsius < -2.0D);
    }

    @Test
    public void compositeFrontSourceAddsIndependentSources() {
        FrontSource first = new FrontSource() {

            @Override
            public FrontSample sample(double x, double z, double timeSeconds) {
                return new FrontSample(-2.0D, 0.1D, 1.0D, 0.0D, 1.0D, 0.0D);
            }
        };
        FrontSource second = new FrontSource() {

            @Override
            public FrontSample sample(double x, double z, double timeSeconds) {
                return new FrontSample(-3.0D, 0.2D, 2.0D, 0.0D, 2.0D, 0.0D);
            }
        };
        CompositeFrontSource composite = new CompositeFrontSource(first, second);

        FrontSample sample = composite.sample(0.0D, 0.0D, 0.0D);
        assertEquals(-5.0D, sample.temperatureOffsetCelsius, 1.0E-9D);
        assertEquals(0.3D, sample.humidityOffset, 1.0E-9D);
        assertEquals(3.0D, sample.pressureOffsetHpa, 1.0E-9D);
        assertEquals(
            2,
            composite.sources()
                .size());
    }
}
