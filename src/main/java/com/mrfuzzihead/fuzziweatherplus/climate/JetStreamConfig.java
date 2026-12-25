package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Bounded tuning for the pure upper-level jet stream.
 *
 * <p>
 * This is a design-level synoptic model, not a primitive-equation solver. The jet is a straight-flow band whose axis
 * meanders across the flow, whose speed varies along the axis as a wave, and whose peak is modulated by a nearby
 * low-pressure anomaly, the season and an explicit intensity scale. All values are clamped to finite safe ranges so
 * an invalid pack config can never inject NaN, infinity or an unbounded wind.
 * </p>
 *
 * <p>
 * {@link #defaults()} is deliberately equivalent to the original M2 {@code JetStreamWindSource}: direction east,
 * 24 m/s peak, 1,800 m width, 8,000 m wavelength, 0.15 wave amplitude, 12 m/s phase speed, 0.08 cross-flow and no
 * meander, pressure, seasonal, vertical or front-lift coupling. Existing worlds therefore keep their previous
 * behavior until a knob is changed.
 * </p>
 */
public final class JetStreamConfig {

    public static final double DEFAULT_AXIS_OFFSET_METERS = 0.0D;
    public static final double DEFAULT_DIRECTION_DEGREES = 90.0D;
    public static final double DEFAULT_PEAK_SPEED_MPS = 24.0D;
    public static final double DEFAULT_WIDTH_METERS = 1800.0D;
    public static final double DEFAULT_WAVELENGTH_METERS = 8000.0D;
    public static final double DEFAULT_WAVE_AMPLITUDE = 0.15D;
    public static final double DEFAULT_PHASE_SPEED_MPS = 12.0D;
    public static final double DEFAULT_MEANDER_AMPLITUDE_METERS = 0.0D;
    public static final double DEFAULT_MEANDER_WAVELENGTH_METERS = 12000.0D;
    public static final double DEFAULT_PHASE_OFFSET_RADIANS = 0.0D;
    public static final double DEFAULT_LOW_PRESSURE_COUPLING = 0.0D;
    public static final double DEFAULT_LOW_PRESSURE_SCALE_HPA = 20.0D;
    public static final double DEFAULT_SEASONAL_AMPLITUDE = 0.0D;
    public static final double DEFAULT_INTENSITY_SCALE = 1.0D;
    public static final double DEFAULT_VERTICAL_COUPLING = 0.0D;
    public static final double DEFAULT_CORE_HEIGHT_METERS = 6000.0D;
    public static final double DEFAULT_HALF_WIDTH_METERS = 3000.0D;
    public static final double DEFAULT_FRONT_LIFT_COUPLING = 0.0D;
    public static final double DEFAULT_MAX_SPEED_MPS = 120.0D;
    public static final double DEFAULT_CROSS_FLOW_FRACTION = 0.08D;

    public final double axisOffsetMeters;
    public final double directionDegrees;
    public final double peakSpeedMps;
    public final double widthMeters;
    public final double wavelengthMeters;
    public final double waveAmplitude;
    public final double phaseSpeedMps;
    public final double meanderAmplitudeMeters;
    public final double meanderWavelengthMeters;
    public final double phaseOffsetRadians;
    public final double lowPressureCoupling;
    public final double lowPressureScaleHpa;
    public final double seasonalAmplitude;
    public final double intensityScale;
    public final boolean southernHemisphere;
    public final double verticalCoupling;
    public final double coreHeightMeters;
    public final double halfWidthMeters;
    public final double frontLiftCoupling;
    public final double maxSpeedMps;
    public final double crossFlowFraction;

    private JetStreamConfig(Builder builder) {
        this.axisOffsetMeters = clamp(
            finiteOrDefault(builder.axisOffsetMeters, DEFAULT_AXIS_OFFSET_METERS),
            -8192.0D,
            8192.0D);
        this.directionDegrees = normalizeDirection(
            finiteOrDefault(builder.directionDegrees, DEFAULT_DIRECTION_DEGREES));
        this.peakSpeedMps = clamp(finiteOrDefault(builder.peakSpeedMps, DEFAULT_PEAK_SPEED_MPS), 0.0D, 120.0D);
        this.widthMeters = clamp(finiteOrDefault(builder.widthMeters, DEFAULT_WIDTH_METERS), 100.0D, 20000.0D);
        this.wavelengthMeters = clamp(
            finiteOrDefault(builder.wavelengthMeters, DEFAULT_WAVELENGTH_METERS),
            500.0D,
            100000.0D);
        this.waveAmplitude = clamp(finiteOrDefault(builder.waveAmplitude, DEFAULT_WAVE_AMPLITUDE), 0.0D, 0.8D);
        this.phaseSpeedMps = clamp(finiteOrDefault(builder.phaseSpeedMps, DEFAULT_PHASE_SPEED_MPS), -100.0D, 100.0D);
        this.meanderAmplitudeMeters = clamp(
            finiteOrDefault(builder.meanderAmplitudeMeters, DEFAULT_MEANDER_AMPLITUDE_METERS),
            0.0D,
            8192.0D);
        this.meanderWavelengthMeters = clamp(
            finiteOrDefault(builder.meanderWavelengthMeters, DEFAULT_MEANDER_WAVELENGTH_METERS),
            500.0D,
            100000.0D);
        this.phaseOffsetRadians = clamp(
            finiteOrDefault(builder.phaseOffsetRadians, DEFAULT_PHASE_OFFSET_RADIANS),
            -Math.PI * 2.0D,
            Math.PI * 2.0D);
        this.lowPressureCoupling = clamp(
            finiteOrDefault(builder.lowPressureCoupling, DEFAULT_LOW_PRESSURE_COUPLING),
            0.0D,
            2.0D);
        this.lowPressureScaleHpa = clamp(
            finiteOrDefault(builder.lowPressureScaleHpa, DEFAULT_LOW_PRESSURE_SCALE_HPA),
            1.0D,
            100.0D);
        this.seasonalAmplitude = clamp(
            finiteOrDefault(builder.seasonalAmplitude, DEFAULT_SEASONAL_AMPLITUDE),
            0.0D,
            0.5D);
        this.intensityScale = clamp(finiteOrDefault(builder.intensityScale, DEFAULT_INTENSITY_SCALE), 0.0D, 2.0D);
        this.southernHemisphere = builder.southernHemisphere;
        this.verticalCoupling = clamp(finiteOrDefault(builder.verticalCoupling, DEFAULT_VERTICAL_COUPLING), 0.0D, 1.0D);
        this.coreHeightMeters = clamp(
            finiteOrDefault(builder.coreHeightMeters, DEFAULT_CORE_HEIGHT_METERS),
            3000.0D,
            12000.0D);
        this.halfWidthMeters = clamp(
            finiteOrDefault(builder.halfWidthMeters, DEFAULT_HALF_WIDTH_METERS),
            500.0D,
            6000.0D);
        this.frontLiftCoupling = clamp(
            finiteOrDefault(builder.frontLiftCoupling, DEFAULT_FRONT_LIFT_COUPLING),
            0.0D,
            1.0D);
        this.maxSpeedMps = clamp(finiteOrDefault(builder.maxSpeedMps, DEFAULT_MAX_SPEED_MPS), 0.0D, 200.0D);
        this.crossFlowFraction = clamp(
            finiteOrDefault(builder.crossFlowFraction, DEFAULT_CROSS_FLOW_FRACTION),
            0.0D,
            0.25D);
    }

    public static JetStreamConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** True when this config reproduces the original M2 jet band. */
    public boolean isLegacyEquivalent() {
        return axisOffsetMeters == DEFAULT_AXIS_OFFSET_METERS && directionDegrees == DEFAULT_DIRECTION_DEGREES
            && peakSpeedMps == DEFAULT_PEAK_SPEED_MPS
            && widthMeters == DEFAULT_WIDTH_METERS
            && wavelengthMeters == DEFAULT_WAVELENGTH_METERS
            && waveAmplitude == DEFAULT_WAVE_AMPLITUDE
            && phaseSpeedMps == DEFAULT_PHASE_SPEED_MPS
            && meanderAmplitudeMeters == DEFAULT_MEANDER_AMPLITUDE_METERS
            && meanderWavelengthMeters == DEFAULT_MEANDER_WAVELENGTH_METERS
            && phaseOffsetRadians == DEFAULT_PHASE_OFFSET_RADIANS
            && lowPressureCoupling == DEFAULT_LOW_PRESSURE_COUPLING
            && lowPressureScaleHpa == DEFAULT_LOW_PRESSURE_SCALE_HPA
            && seasonalAmplitude == DEFAULT_SEASONAL_AMPLITUDE
            && intensityScale == DEFAULT_INTENSITY_SCALE
            && !southernHemisphere
            && verticalCoupling == DEFAULT_VERTICAL_COUPLING
            && coreHeightMeters == DEFAULT_CORE_HEIGHT_METERS
            && halfWidthMeters == DEFAULT_HALF_WIDTH_METERS
            && frontLiftCoupling == DEFAULT_FRONT_LIFT_COUPLING
            && maxSpeedMps == DEFAULT_MAX_SPEED_MPS
            && crossFlowFraction == DEFAULT_CROSS_FLOW_FRACTION;
    }

    /** True when the jet can change synoptic flow, fronts or vertical profiles beyond the legacy band. */
    public boolean affectsSynopticFields() {
        return !isLegacyEquivalent();
    }

    private static double normalizeDirection(double value) {
        double wrapped = value % 360.0D;
        if (wrapped < 0.0D) wrapped += 360.0D;
        if (wrapped >= 360.0D) wrapped -= 360.0D;
        return wrapped;
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    private static double clamp(double value, double minimum, double maximum) {
        if (value < minimum) return minimum;
        if (value > maximum) return maximum;
        return value;
    }

    public static final class Builder {

        private double axisOffsetMeters = DEFAULT_AXIS_OFFSET_METERS;
        private double directionDegrees = DEFAULT_DIRECTION_DEGREES;
        private double peakSpeedMps = DEFAULT_PEAK_SPEED_MPS;
        private double widthMeters = DEFAULT_WIDTH_METERS;
        private double wavelengthMeters = DEFAULT_WAVELENGTH_METERS;
        private double waveAmplitude = DEFAULT_WAVE_AMPLITUDE;
        private double phaseSpeedMps = DEFAULT_PHASE_SPEED_MPS;
        private double meanderAmplitudeMeters = DEFAULT_MEANDER_AMPLITUDE_METERS;
        private double meanderWavelengthMeters = DEFAULT_MEANDER_WAVELENGTH_METERS;
        private double phaseOffsetRadians = DEFAULT_PHASE_OFFSET_RADIANS;
        private double lowPressureCoupling = DEFAULT_LOW_PRESSURE_COUPLING;
        private double lowPressureScaleHpa = DEFAULT_LOW_PRESSURE_SCALE_HPA;
        private double seasonalAmplitude = DEFAULT_SEASONAL_AMPLITUDE;
        private double intensityScale = DEFAULT_INTENSITY_SCALE;
        private boolean southernHemisphere;
        private double verticalCoupling = DEFAULT_VERTICAL_COUPLING;
        private double coreHeightMeters = DEFAULT_CORE_HEIGHT_METERS;
        private double halfWidthMeters = DEFAULT_HALF_WIDTH_METERS;
        private double frontLiftCoupling = DEFAULT_FRONT_LIFT_COUPLING;
        private double maxSpeedMps = DEFAULT_MAX_SPEED_MPS;
        private double crossFlowFraction = DEFAULT_CROSS_FLOW_FRACTION;

        private Builder() {}

        public Builder axisOffsetMeters(double value) {
            this.axisOffsetMeters = value;
            return this;
        }

        public Builder directionDegrees(double value) {
            this.directionDegrees = value;
            return this;
        }

        public Builder peakSpeedMps(double value) {
            this.peakSpeedMps = value;
            return this;
        }

        public Builder widthMeters(double value) {
            this.widthMeters = value;
            return this;
        }

        public Builder wavelengthMeters(double value) {
            this.wavelengthMeters = value;
            return this;
        }

        public Builder waveAmplitude(double value) {
            this.waveAmplitude = value;
            return this;
        }

        public Builder phaseSpeedMps(double value) {
            this.phaseSpeedMps = value;
            return this;
        }

        public Builder meanderAmplitudeMeters(double value) {
            this.meanderAmplitudeMeters = value;
            return this;
        }

        public Builder meanderWavelengthMeters(double value) {
            this.meanderWavelengthMeters = value;
            return this;
        }

        public Builder phaseOffsetRadians(double value) {
            this.phaseOffsetRadians = value;
            return this;
        }

        public Builder lowPressureCoupling(double value) {
            this.lowPressureCoupling = value;
            return this;
        }

        public Builder lowPressureScaleHpa(double value) {
            this.lowPressureScaleHpa = value;
            return this;
        }

        public Builder seasonalAmplitude(double value) {
            this.seasonalAmplitude = value;
            return this;
        }

        public Builder intensityScale(double value) {
            this.intensityScale = value;
            return this;
        }

        public Builder southernHemisphere(boolean value) {
            this.southernHemisphere = value;
            return this;
        }

        public Builder verticalCoupling(double value) {
            this.verticalCoupling = value;
            return this;
        }

        public Builder coreHeightMeters(double value) {
            this.coreHeightMeters = value;
            return this;
        }

        public Builder halfWidthMeters(double value) {
            this.halfWidthMeters = value;
            return this;
        }

        public Builder frontLiftCoupling(double value) {
            this.frontLiftCoupling = value;
            return this;
        }

        public Builder maxSpeedMps(double value) {
            this.maxSpeedMps = value;
            return this;
        }

        public Builder crossFlowFraction(double value) {
            this.crossFlowFraction = value;
            return this;
        }

        public JetStreamConfig build() {
            return new JetStreamConfig(this);
        }
    }
}
