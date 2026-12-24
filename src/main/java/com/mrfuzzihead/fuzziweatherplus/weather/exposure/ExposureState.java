package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Immutable player exposure state carried between samples. */
public final class ExposureState {

    private final double wetness01;
    private final double chill01;

    public ExposureState(double wetness01, double chill01) {
        this.wetness01 = clamp01(wetness01);
        this.chill01 = clamp01(chill01);
    }

    public static ExposureState neutral() {
        return new ExposureState(0.0D, 0.0D);
    }

    public double getWetness01() {
        return wetness01;
    }

    public double getChill01() {
        return chill01;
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
