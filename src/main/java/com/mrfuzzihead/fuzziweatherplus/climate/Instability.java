package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Small normalized instability proxy, not CAPE. It is a composition of warmth, moisture and low pressure intended
 * to give later storm modes a stable environmental input without pretending to solve parcel thermodynamics.
 */
public final class Instability {

    private Instability() {}

    public static double instability01(double temperatureCelsius, double relativeHumidity, double pressureHpa) {
        return instability01(temperatureCelsius, relativeHumidity, pressureHpa, 0.0D);
    }

    /**
     * @param lift01 normalized frontal/outflow lift. It is a small additive convergence term, not a full lifting
     *               parcel calculation.
     */
    public static double instability01(double temperatureCelsius, double relativeHumidity, double pressureHpa,
        double lift01) {
        double warmth = clamp01((temperatureCelsius - 0.0D) / 30.0D);
        double moisture = clamp01(relativeHumidity);
        double lowPressure = clamp01((1013.25D - pressureHpa) / 30.0D);
        return clamp01(0.45D * warmth + 0.35D * moisture + 0.20D * lowPressure + 0.25D * clamp01(lift01));
    }

    public static double capeProxyJPerKg(double instability01) {
        return clamp01(instability01) * 3000.0D;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
