package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Pure mapping from exposure readings to gameplay and audio scale factors. */
public final class ExposureEffects {

    private ExposureEffects() {}

    public static double movementScale(ExposureReading reading) {
        if (reading == null) {
            return 1.0D;
        }
        return 1.0D - clamp01(reading.getMovementPenalty01());
    }

    public static double miningScale(ExposureReading reading) {
        if (reading == null) {
            return 1.0D;
        }
        return 1.0D - clamp01(reading.getMiningPenalty01());
    }

    public static double windAudioFactor(ExposureReading reading) {
        if (reading == null) {
            return 1.0D;
        }
        return Math.max(0.05D, 1.0D - clamp01(reading.getWindBlock01()));
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        if (value < 0.0D) {
            return 0.0D;
        }
        if (value > 1.0D) {
            return 1.0D;
        }
        return value;
    }
}
