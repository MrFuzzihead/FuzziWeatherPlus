package com.mrfuzzihead.fuzziweatherplus.climate;

/** Immutable point climate sample. SI units are used at this boundary. */
public final class ClimateSample {

    public final double temperatureCelsius;
    public final double normalizedTemperature;
    public final double relativeHumidity;
    public final double elevationMeters;
    public final double dewPointCelsius;
    public final double pressureHpa;
    public final double windXMps;
    public final double windZMps;
    public final double vapourPressureHpa;
    public final double mixingRatioGPerKg;
    public final double instability01;
    public final double capeProxyJPerKg;
    public final double lift01;

    public ClimateSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double elevationMeters) {
        this(
            temperatureCelsius,
            normalizedTemperature,
            relativeHumidity,
            elevationMeters,
            Temperature.dewPointCelsius(temperatureCelsius, relativeHumidity),
            Temperature.pressureHpaAtElevation(elevationMeters, 1013.25D),
            0.0D,
            0.0D);
    }

    public ClimateSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double elevationMeters, double dewPointCelsius, double pressureHpa, double windXMps, double windZMps) {
        this(
            temperatureCelsius,
            normalizedTemperature,
            relativeHumidity,
            elevationMeters,
            dewPointCelsius,
            pressureHpa,
            windXMps,
            windZMps,
            Humidity.vapourPressureHpa(temperatureCelsius, relativeHumidity),
            Humidity.mixingRatioGPerKg(temperatureCelsius, relativeHumidity, pressureHpa),
            0.0D);
    }

    public ClimateSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double elevationMeters, double dewPointCelsius, double pressureHpa, double windXMps, double windZMps,
        double vapourPressureHpa, double mixingRatioGPerKg) {
        this(
            temperatureCelsius,
            normalizedTemperature,
            relativeHumidity,
            elevationMeters,
            dewPointCelsius,
            pressureHpa,
            windXMps,
            windZMps,
            vapourPressureHpa,
            mixingRatioGPerKg,
            0.0D);
    }

    public ClimateSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double elevationMeters, double dewPointCelsius, double pressureHpa, double windXMps, double windZMps,
        double vapourPressureHpa, double mixingRatioGPerKg, double lift01) {
        this.temperatureCelsius = temperatureCelsius;
        this.normalizedTemperature = clamp(normalizedTemperature);
        this.relativeHumidity = clamp(relativeHumidity);
        this.elevationMeters = elevationMeters;
        this.dewPointCelsius = dewPointCelsius;
        this.pressureHpa = pressureHpa;
        this.windXMps = windXMps;
        this.windZMps = windZMps;
        this.vapourPressureHpa = vapourPressureHpa;
        this.mixingRatioGPerKg = mixingRatioGPerKg;
        this.lift01 = clamp(lift01);
        this.instability01 = Instability
            .instability01(temperatureCelsius, this.relativeHumidity, pressureHpa, this.lift01);
        this.capeProxyJPerKg = Instability.capeProxyJPerKg(this.instability01);
    }

    public double temperatureFahrenheit() {
        return Temperature.celsiusToFahrenheit(temperatureCelsius);
    }

    public String formatTemperature(TemperatureUnit unit) {
        return unit.format(temperatureCelsius);
    }

    public String formatDewPoint(TemperatureUnit unit) {
        return unit.format(dewPointCelsius);
    }

    private static double clamp(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
