package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

/** Immutable environmental input sampled for one exposure evaluation. */
public final class ExposureInput {

    private final double airTemperatureCelsius;
    private final double windSpeedMps;
    private final double precipitationIntensity01;
    private final PrecipitationType precipitationType;
    private final ShelterSample shelter;
    private final double daylight01;

    public ExposureInput(double airTemperatureCelsius, double windSpeedMps, double precipitationIntensity01,
        PrecipitationType precipitationType, ShelterSample shelter, double daylight01) {
        this.airTemperatureCelsius = finiteOrZero(airTemperatureCelsius);
        this.windSpeedMps = Math.max(0.0D, finiteOrZero(windSpeedMps));
        this.precipitationIntensity01 = clamp01(precipitationIntensity01);
        this.precipitationType = precipitationType == null ? PrecipitationType.RAIN : precipitationType;
        this.shelter = shelter == null ? ShelterSample.open() : shelter;
        this.daylight01 = clamp01(daylight01);
    }

    public static ExposureInput of(double airTemperatureCelsius, double windSpeedMps, double precipitationIntensity01,
        PrecipitationType precipitationType, ShelterSample shelter, double daylight01) {
        return new ExposureInput(
            airTemperatureCelsius,
            windSpeedMps,
            precipitationIntensity01,
            precipitationType,
            shelter,
            daylight01);
    }

    public static Builder builder() {
        return new Builder();
    }

    public double getAirTemperatureCelsius() {
        return airTemperatureCelsius;
    }

    public double getWindSpeedMps() {
        return windSpeedMps;
    }

    public double getPrecipitationIntensity01() {
        return precipitationIntensity01;
    }

    public PrecipitationType getPrecipitationType() {
        return precipitationType;
    }

    public ShelterSample getShelter() {
        return shelter;
    }

    public double getDaylight01() {
        return daylight01;
    }

    public static final class Builder {

        private double airTemperatureCelsius;
        private double windSpeedMps;
        private double precipitationIntensity01;
        private PrecipitationType precipitationType = PrecipitationType.RAIN;
        private ShelterSample shelter = ShelterSample.open();
        private double daylight01;

        private Builder() {}

        public Builder withAirTemperatureCelsius(double value) {
            this.airTemperatureCelsius = value;
            return this;
        }

        public Builder withWindSpeedMps(double value) {
            this.windSpeedMps = value;
            return this;
        }

        public Builder withPrecipitationIntensity01(double value) {
            this.precipitationIntensity01 = value;
            return this;
        }

        public Builder withPrecipitationType(PrecipitationType value) {
            this.precipitationType = value;
            return this;
        }

        public Builder withShelter(ShelterSample value) {
            this.shelter = value;
            return this;
        }

        public Builder withDaylight01(double value) {
            this.daylight01 = value;
            return this;
        }

        public ExposureInput build() {
            return new ExposureInput(
                airTemperatureCelsius,
                windSpeedMps,
                precipitationIntensity01,
                precipitationType,
                shelter,
                daylight01);
        }
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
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
