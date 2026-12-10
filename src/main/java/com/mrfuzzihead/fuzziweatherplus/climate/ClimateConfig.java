package com.mrfuzzihead.fuzziweatherplus.climate;

/** Physical mapping and broad climate envelope. All temperatures are Celsius and elevations are metres. */
public final class ClimateConfig {

    public static final double WORLD_TICKS_PER_DAY = 24000.0D;

    private final double minTemperatureCelsius;
    private final double maxTemperatureCelsius;
    private final double referenceElevationMeters;
    private final double lapseRateCelsiusPerMeter;
    private final double diurnalAmplitudeCelsius;
    private final double seasonAmplitudeCelsius;
    private final double daysPerSeason;
    private final double seasonHumidityAmplitude;
    private final boolean southernHemisphere;
    private final TemperatureUnit temperatureUnit;
    private final double seaLevelPressureHpa;

    public ClimateConfig(double minTemperatureCelsius, double maxTemperatureCelsius, double referenceElevationMeters,
        double lapseRateCelsiusPerMeter, double diurnalAmplitudeCelsius, double seasonAmplitudeCelsius,
        double daysPerSeason) {
        this(
            minTemperatureCelsius,
            maxTemperatureCelsius,
            referenceElevationMeters,
            lapseRateCelsiusPerMeter,
            diurnalAmplitudeCelsius,
            seasonAmplitudeCelsius,
            daysPerSeason,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false);
    }

    public ClimateConfig(double minTemperatureCelsius, double maxTemperatureCelsius, double referenceElevationMeters,
        double lapseRateCelsiusPerMeter, double diurnalAmplitudeCelsius, double seasonAmplitudeCelsius,
        double daysPerSeason, TemperatureUnit temperatureUnit, double seaLevelPressureHpa) {
        this(
            minTemperatureCelsius,
            maxTemperatureCelsius,
            referenceElevationMeters,
            lapseRateCelsiusPerMeter,
            diurnalAmplitudeCelsius,
            seasonAmplitudeCelsius,
            daysPerSeason,
            temperatureUnit,
            seaLevelPressureHpa,
            0.0D,
            false);
    }

    public ClimateConfig(double minTemperatureCelsius, double maxTemperatureCelsius, double referenceElevationMeters,
        double lapseRateCelsiusPerMeter, double diurnalAmplitudeCelsius, double seasonAmplitudeCelsius,
        double daysPerSeason, TemperatureUnit temperatureUnit, double seaLevelPressureHpa,
        double seasonHumidityAmplitude, boolean southernHemisphere) {
        this.minTemperatureCelsius = minTemperatureCelsius;
        this.maxTemperatureCelsius = maxTemperatureCelsius;
        this.referenceElevationMeters = referenceElevationMeters;
        this.lapseRateCelsiusPerMeter = lapseRateCelsiusPerMeter;
        this.diurnalAmplitudeCelsius = diurnalAmplitudeCelsius;
        this.seasonAmplitudeCelsius = seasonAmplitudeCelsius;
        if (!(maxTemperatureCelsius > minTemperatureCelsius)) {
            throw new IllegalArgumentException("maxTemperatureCelsius must exceed minTemperatureCelsius");
        }
        if (referenceElevationMeters < -1000.0D || !Double.isFinite(referenceElevationMeters)) {
            throw new IllegalArgumentException("referenceElevationMeters must be finite");
        }
        if (lapseRateCelsiusPerMeter < 0.0D || !Double.isFinite(lapseRateCelsiusPerMeter)) {
            throw new IllegalArgumentException("lapseRateCelsiusPerMeter must be finite and non-negative");
        }
        if (diurnalAmplitudeCelsius < 0.0D || !Double.isFinite(diurnalAmplitudeCelsius)) {
            throw new IllegalArgumentException("diurnalAmplitudeCelsius must be finite and non-negative");
        }
        if (seasonAmplitudeCelsius < 0.0D || !Double.isFinite(seasonAmplitudeCelsius)) {
            throw new IllegalArgumentException("seasonAmplitudeCelsius must be finite and non-negative");
        }
        if (daysPerSeason < 1.0D || !Double.isFinite(daysPerSeason)) {
            throw new IllegalArgumentException("daysPerSeason must be finite and at least 1");
        }
        if (seaLevelPressureHpa <= 0.0D || !Double.isFinite(seaLevelPressureHpa)) {
            throw new IllegalArgumentException("seaLevelPressureHpa must be finite and positive");
        }
        this.daysPerSeason = daysPerSeason;
        this.temperatureUnit = temperatureUnit == null ? TemperatureUnit.FAHRENHEIT : temperatureUnit;
        this.seaLevelPressureHpa = seaLevelPressureHpa;
        this.seasonHumidityAmplitude = Math.max(0.0D, seasonHumidityAmplitude);
        this.southernHemisphere = southernHemisphere;
    }

    public static ClimateConfig defaults() {
        return new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 0.0D, 7.0D, TemperatureUnit.FAHRENHEIT, 1013.25D);
    }

    public double celsiusFromNormalized(double normalizedTemperature) {
        return minTemperatureCelsius + clamp01(normalizedTemperature) * (maxTemperatureCelsius - minTemperatureCelsius);
    }

    public double normalizedFromCelsius(double temperatureCelsius) {
        return clamp01((temperatureCelsius - minTemperatureCelsius) / (maxTemperatureCelsius - minTemperatureCelsius));
    }

    public double elevationOffsetCelsius(double elevationMeters) {
        return (referenceElevationMeters - elevationMeters) * lapseRateCelsiusPerMeter;
    }

    public double diurnalOffsetCelsius(double dayFraction) {
        return diurnalAmplitudeCelsius * Math.sin(dayFraction * Math.PI * 2.0D);
    }

    public double minTemperatureCelsius() {
        return minTemperatureCelsius;
    }

    public double maxTemperatureCelsius() {
        return maxTemperatureCelsius;
    }

    public double referenceElevationMeters() {
        return referenceElevationMeters;
    }

    public double lapseRateCelsiusPerMeter() {
        return lapseRateCelsiusPerMeter;
    }

    public double diurnalAmplitudeCelsius() {
        return diurnalAmplitudeCelsius;
    }

    public double seasonAmplitudeCelsius() {
        return seasonAmplitudeCelsius;
    }

    public double daysPerSeason() {
        return daysPerSeason;
    }

    public double seasonHumidityAmplitude() {
        return seasonHumidityAmplitude;
    }

    public boolean southernHemisphere() {
        return southernHemisphere;
    }

    public TemperatureUnit temperatureUnit() {
        return temperatureUnit;
    }

    public double seaLevelPressureHpa() {
        return seaLevelPressureHpa;
    }

    public String formatTemperature(double celsius) {
        return temperatureUnit.format(celsius);
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
