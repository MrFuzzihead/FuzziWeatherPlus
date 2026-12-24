package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Immutable result of one exposure model step or preview. */
public final class ExposureReading {

    private final ExposureState state;
    private final double effectiveTemperatureCelsius;
    private final double airTemperatureCelsius;
    private final double exposedWindMps;
    private final double windBlock01;
    private final double sunDry01;
    private final double heatSource01;
    private final double precipitationIntensity01;
    private final double shelterRainBlock01;
    private final ShelterClass shelterClass;
    private final double movementPenalty01;
    private final double miningPenalty01;
    private final double daylight01;

    public ExposureReading(ExposureState state, double effectiveTemperatureCelsius, double airTemperatureCelsius,
        double exposedWindMps, double windBlock01, double sunDry01, double heatSource01,
        double precipitationIntensity01, double shelterRainBlock01, ShelterClass shelterClass, double movementPenalty01,
        double miningPenalty01, double daylight01) {
        this.state = state == null ? ExposureState.neutral() : state;
        this.effectiveTemperatureCelsius = sanitizeTemperature(effectiveTemperatureCelsius);
        this.airTemperatureCelsius = sanitizeTemperature(airTemperatureCelsius);
        this.exposedWindMps = nonNegativeFinite(exposedWindMps);
        this.windBlock01 = clamp01(windBlock01);
        this.sunDry01 = clamp01(sunDry01);
        this.heatSource01 = clamp01(heatSource01);
        this.precipitationIntensity01 = clamp01(precipitationIntensity01);
        this.shelterRainBlock01 = clamp01(shelterRainBlock01);
        this.shelterClass = shelterClass == null ? ShelterClass.OPEN : shelterClass;
        this.movementPenalty01 = clamp01(movementPenalty01);
        this.miningPenalty01 = clamp01(miningPenalty01);
        this.daylight01 = clamp01(daylight01);
    }

    public static ExposureReading neutral(ExposureConfig config) {
        return new ExposureReading(
            ExposureState.neutral(),
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            ShelterClass.OPEN,
            0.0D,
            0.0D,
            0.0D);
    }

    public ExposureState getState() {
        return state;
    }

    public double getEffectiveTemperatureCelsius() {
        return effectiveTemperatureCelsius;
    }

    public double getAirTemperatureCelsius() {
        return airTemperatureCelsius;
    }

    public double getExposedWindMps() {
        return exposedWindMps;
    }

    public double getWindBlock01() {
        return windBlock01;
    }

    public double getSunDry01() {
        return sunDry01;
    }

    public double getHeatSource01() {
        return heatSource01;
    }

    public double getPrecipitationIntensity01() {
        return precipitationIntensity01;
    }

    public double getShelterRainBlock01() {
        return shelterRainBlock01;
    }

    public ShelterClass getShelterClass() {
        return shelterClass;
    }

    public double getMovementPenalty01() {
        return movementPenalty01;
    }

    public double getMiningPenalty01() {
        return miningPenalty01;
    }

    public double getDaylight01() {
        return daylight01;
    }

    private static double sanitizeTemperature(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        return value;
    }

    private static double nonNegativeFinite(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0.0D) {
            return 0.0D;
        }
        return value;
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
