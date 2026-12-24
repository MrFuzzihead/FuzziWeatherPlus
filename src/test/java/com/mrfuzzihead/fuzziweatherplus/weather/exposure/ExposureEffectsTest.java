package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ExposureEffectsTest {

    private static final double TOLERANCE = 1.0E-9D;

    private static ExposureReading reading(double windBlock, double movementPenalty, double miningPenalty) {
        return new ExposureReading(
            ExposureState.neutral(),
            20.0D,
            20.0D,
            0.0D,
            windBlock,
            1.0D,
            0.0D,
            0.0D,
            0.0D,
            ShelterClass.OPEN,
            movementPenalty,
            miningPenalty,
            1.0D);
    }

    @Test
    public void movementAndMiningScalesSubtractPenalties() {
        ExposureReading sample = reading(0.5D, 0.10D, 0.08D);
        assertEquals(0.90D, ExposureEffects.movementScale(sample), TOLERANCE);
        assertEquals(0.92D, ExposureEffects.miningScale(sample), TOLERANCE);
    }

    @Test
    public void windAudioFactorIsClippedAtFloor() {
        assertEquals(1.0D, ExposureEffects.windAudioFactor(reading(0.0D, 0.0D, 0.0D)), TOLERANCE);
        assertEquals(0.5D, ExposureEffects.windAudioFactor(reading(0.5D, 0.0D, 0.0D)), TOLERANCE);
        assertEquals(0.05D, ExposureEffects.windAudioFactor(reading(0.95D, 0.0D, 0.0D)), TOLERANCE);
        assertEquals(0.05D, ExposureEffects.windAudioFactor(reading(1.0D, 0.0D, 0.0D)), TOLERANCE);
    }

    @Test
    public void nullReadingIsNeutralForAllEffects() {
        assertEquals(1.0D, ExposureEffects.movementScale(null), TOLERANCE);
        assertEquals(1.0D, ExposureEffects.miningScale(null), TOLERANCE);
        assertEquals(1.0D, ExposureEffects.windAudioFactor(null), TOLERANCE);
    }
}
