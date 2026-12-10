package com.mrfuzzihead.fuzziweatherplus.climate;

/** Temperature and humidity conversion helpers. All internal climate values are Celsius. */
public final class Temperature {

    private Temperature() {}

    public static double celsiusToFahrenheit(double celsius) {
        return celsius * 9.0D / 5.0D + 32.0D;
    }

    public static double fahrenheitToCelsius(double fahrenheit) {
        return (fahrenheit - 32.0D) * 5.0D / 9.0D;
    }

    /**
     * Magnus/Tetens approximation. Relative humidity is 0..1.
     *
     * @return dew point in Celsius, or {@code temperatureCelsius} when humidity is at/above saturation
     */
    public static double dewPointCelsius(double temperatureCelsius, double relativeHumidity) {
        double rh = clamp01(relativeHumidity);
        if (rh >= 0.999D) return temperatureCelsius;
        if (rh <= 0.001D) return temperatureCelsius - 40.0D;
        double gamma = Math.log(rh) + 17.625D * temperatureCelsius / (243.04D + temperatureCelsius);
        return 243.04D * gamma / (17.625D - gamma);
    }

    /** Standard-atmosphere pressure approximation at an elevation in metres. */
    public static double pressureHpaAtElevation(double elevationMeters, double seaLevelPressureHpa) {
        double base = seaLevelPressureHpa;
        double ratio = 1.0D - 2.25577E-5D * elevationMeters;
        if (ratio < 0.01D) ratio = 0.01D;
        return base * Math.pow(ratio, 5.25588D);
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
