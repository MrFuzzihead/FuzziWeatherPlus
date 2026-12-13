package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class SyncedWeatherFieldTest {

    @Test
    public void clientFieldMatchesTheServerShapeContract() {
        SyncedWeatherField field = new SyncedWeatherField();
        field.update(
            Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F, PrecipitationType.SNOW)),
            0.55D);

        assertEquals(0.8F, field.intensityAt(0.0D, 0.0D), 1.0E-6D);
        assertEquals(PrecipitationType.SNOW, field.typeAt(0.0D, 0.0D));
        assertTrue(field.intensityAt(400.0D, 0.0D) <= 1.0E-6D);
        assertTrue(field.isActive());
    }

    @Test
    public void squallLineExtendsAcrossTheWindAndCarriesHail() {
        SyncedWeatherField field = new SyncedWeatherField();
        field.update(
            Collections.singletonList(
                new SyncedStorm(
                    1L,
                    0.0D,
                    0.0D,
                    300.0D,
                    0.8F,
                    PrecipitationType.RAIN,
                    StormMode.SQUALL_LINE,
                    0.6F,
                    2.6F,
                    (float) (Math.PI * 0.5D))),
            0.55D);

        assertTrue(field.intensityAt(0.0D, 600.0D) > 0.0D);
        assertEquals(0.0D, field.intensityAt(600.0D, 0.0D), 1.0E-6D);
        assertTrue(field.hailAt(0.0D, 0.0D) > 0.0D);
    }

    @Test
    public void clientFieldUsesMaximumForOverlap() {
        SyncedWeatherField field = new SyncedWeatherField();
        field.update(
            Arrays.asList(
                new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F, PrecipitationType.SNOW),
                new SyncedStorm(2L, 0.0D, 0.0D, 400.0D, 0.5F, PrecipitationType.RAIN)),
            0.55D);

        assertEquals(0.8F, field.intensityAt(0.0D, 0.0D), 1.0E-6D);
        assertEquals(PrecipitationType.SNOW, field.typeAt(0.0D, 0.0D));
    }

    @Test
    public void clientSamplingStaysCheapForTheRenderLoop() {
        SyncedWeatherField field = new SyncedWeatherField();
        SyncedStorm[] storms = new SyncedStorm[8];
        for (int i = 0; i < storms.length; i++) {
            storms[i] = new SyncedStorm(i, i * 500.0D, 0.0D, 400.0D, 0.8F);
        }
        field.update(Arrays.asList(storms), 0.55D);

        long start = System.nanoTime();
        double sink = 0.0D;
        for (int i = 0; i < 200_000; i++) {
            sink += field.intensityAt((i % 8) * 500.0D, 0.0D);
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertTrue(sink > 0.0D);
        assertTrue("200k client samples took " + elapsedMs + "ms", elapsedMs < 2000L);
    }

    @Test
    public void clearMakesTheClientFieldInactive() {
        SyncedWeatherField field = new SyncedWeatherField();
        field.update(
            Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F, PrecipitationType.SNOW)),
            0.55D);
        field.clear();

        assertTrue(field.isEmpty());
        assertEquals(0.0D, field.intensityAt(0.0D, 0.0D), 0.0D);
    }
}
