package com.mrfuzzihead.fuzziweatherplus.climate;

/** Warm-rain humidity conversions. The core stores relative humidity as 0..1. */
public final class Humidity {

    private Humidity() {}

    /** Bolton saturation vapour pressure in hPa. */
    public static double saturationVapourPressureHpa(double temperatureCelsius) {
        return 6.112D * Math.exp(17.67D * temperatureCelsius / (temperatureCelsius + 243.5D));
    }

    public static double vapourPressureHpa(double temperatureCelsius, double relativeHumidity) {
        return saturationVapourPressureHpa(temperatureCelsius) * clamp01(relativeHumidity);
    }

    /** Mixing ratio in grams per kilogram. */
    public static double mixingRatioGPerKg(double temperatureCelsius, double relativeHumidity, double pressureHpa) {
        double e = vapourPressureHpa(temperatureCelsius, relativeHumidity);
        double denominator = Math.max(1.0D, pressureHpa - e);
        return 622.0D * e / denominator;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
