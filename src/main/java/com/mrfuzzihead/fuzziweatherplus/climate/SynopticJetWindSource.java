package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Bounded, deterministic upper-level jet stream with meandering axis, along-flow speed waves, pressure coupling,
 * seasonal/intensity modulation and an optional vertical coupling profile.
 *
 * <p>
 * Simplifications, on purpose: one broad Gaussian band, not a primitive-equation jet; flow direction is straight;
 * the meander is a sine wave in the cross-stream direction; speed waves advect at the configured phase speed; a low
 * pressure anomaly multiplies the peak by a linear factor; the seasonal curve is a sine wave peaking in local winter;
 * and vertical structure is a smooth blend between the M2 linear blend toward 6 km and a Gaussian jet core. Every
 * value is finite and capped by {@link JetStreamConfig#maxSpeedMps}.
 * </p>
 */
public final class SynopticJetWindSource implements WindSource {

    private static final double VERTICAL_CORE_FLOOR_METERS = 500.0D;
    private static final double LEGACY_TOP_METERS = 6000.0D;
    private static final double TICKS_PER_SECOND = 20.0D;

    private final JetStreamConfig config;
    private final PressureSource pressureSource;
    private final SeasonClock seasonClock;

    public SynopticJetWindSource(JetStreamConfig config, PressureSource pressureSource, SeasonClock seasonClock) {
        if (config == null) throw new IllegalArgumentException("config");
        this.config = config;
        this.pressureSource = pressureSource;
        this.seasonClock = seasonClock;
    }

    public JetStreamConfig config() {
        return config;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return sample(x, z, timeSeconds).windXMps;
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return sample(x, z, timeSeconds).windZMps;
    }

    /** Samples the upper-level jet and all modulation diagnostics at one point. */
    public JetStreamSample sample(double x, double z, double timeSeconds) {
        double safeX = finiteOrZero(x);
        double safeZ = finiteOrZero(z);
        double safeTime = finiteOrZero(timeSeconds);
        double directionRadians = Math.toRadians(config.directionDegrees);
        double flowX = Math.sin(directionRadians);
        double flowZ = Math.cos(directionRadians);
        double normalX = Math.cos(directionRadians);
        double normalZ = -Math.sin(directionRadians);
        double rightX = -normalX;
        double rightZ = -normalZ;

        double along = safeX * flowX + safeZ * flowZ;
        double cross = safeX * normalX + safeZ * normalZ;
        double advectedAlong = along + config.phaseSpeedMps * safeTime;

        double wavePhase = config.phaseOffsetRadians + advectedAlong / config.wavelengthMeters * Math.PI * 2.0D;
        double waveValue = Math.sin(wavePhase);
        double waveFactor = 1.0D - config.waveAmplitude + config.waveAmplitude * waveValue;
        double meanderPhase = config.phaseOffsetRadians
            + advectedAlong / config.meanderWavelengthMeters * Math.PI * 2.0D;
        double meander = config.meanderAmplitudeMeters * Math.sin(meanderPhase);
        double axisCross = config.axisOffsetMeters + meander;
        double crossOffset = cross - axisCross;
        double offsetRatio = crossOffset / config.widthMeters;
        double envelope = Math.exp(-offsetRatio * offsetRatio);

        double pressureOffset = pressureSource == null ? 0.0D
            : pressureSource.pressureOffsetHpa(safeX, safeZ, safeTime);
        double lowPressure = clamp01(finiteOrZero(-pressureOffset) / config.lowPressureScaleHpa);
        double pressureFactor = 1.0D + config.lowPressureCoupling * lowPressure;

        double yearFraction = seasonFraction(safeTime);
        double winterSignal = -Math.sin((yearFraction + (config.southernHemisphere ? 0.5D : 0.0D)) * Math.PI * 2.0D);
        double seasonalFactor = 1.0D + config.seasonalAmplitude * winterSignal;

        double rawPeak = config.peakSpeedMps * config.intensityScale * pressureFactor * seasonalFactor;
        double peak = clamp(rawPeak, 0.0D, config.maxSpeedMps);
        double axial = peak * envelope * waveFactor;
        double crossFlow = peak * envelope * config.crossFlowFraction;
        double windX = axial * flowX + crossFlow * rightX;
        double windZ = axial * flowZ + crossFlow * rightZ;
        double speed = Math.hypot(windX, windZ);
        if (!Double.isFinite(speed)) {
            windX = 0.0D;
            windZ = 0.0D;
            speed = 0.0D;
        } else if (speed > config.maxSpeedMps && speed > 1.0E-12D) {
            double scale = config.maxSpeedMps / speed;
            windX *= scale;
            windZ *= scale;
            speed = config.maxSpeedMps;
        }
        double streak = clamp01(envelope * waveFactor * pressureFactor);

        return new JetStreamSample(
            safeX,
            safeZ,
            safeTime,
            config.directionDegrees,
            along,
            cross,
            axisCross,
            meander,
            crossOffset,
            clamp01(envelope),
            wavePhase,
            clamp(waveValue, -1.0D, 1.0D),
            clamp(waveFactor, 0.0D, 1.0D),
            lowPressure,
            clamp(seasonalFactor, 0.0D, 2.0D),
            config.intensityScale,
            peak,
            windX,
            windZ,
            speed,
            streak);
    }

    /**
     * Vertical weight of the jet at a height above the surface. With no vertical coupling this is exactly the
     * legacy linear blend to 6 km; with coupling it blends toward a Gaussian core centered on the configured height.
     */
    public double verticalWeight(double relativeHeightMeters) {
        double height = Math.max(0.0D, finiteOrZero(relativeHeightMeters));
        double legacyBlend = clamp01(height / LEGACY_TOP_METERS);
        if (config.verticalCoupling <= 0.0D) return legacyBlend;
        double coreOffset = (height - config.coreHeightMeters) / config.halfWidthMeters;
        double coreShape = Math.exp(-coreOffset * coreOffset);
        double floor = clamp01(height / VERTICAL_CORE_FLOOR_METERS);
        double smoothFloor = floor * floor * (3.0D - 2.0D * floor);
        double coupledShape = clamp01(coreShape * smoothFloor);
        return clamp01(legacyBlend + (coupledShape - legacyBlend) * config.verticalCoupling);
    }

    /** Jet vector scaled by the same vertical weight used by the profile factory at that height. */
    public double windXMpsAtHeight(double x, double z, double timeSeconds, double relativeHeightMeters) {
        JetStreamSample sample = sample(x, z, timeSeconds);
        return sample.windXMps * verticalWeight(relativeHeightMeters);
    }

    public double windZMpsAtHeight(double x, double z, double timeSeconds, double relativeHeightMeters) {
        JetStreamSample sample = sample(x, z, timeSeconds);
        return sample.windZMps * verticalWeight(relativeHeightMeters);
    }

    private double seasonFraction(double timeSeconds) {
        if (seasonClock == null) return 0.0D;
        long ticks = Math.round(timeSeconds * TICKS_PER_SECOND);
        double fraction = seasonClock.yearFraction(ticks);
        if (!Double.isFinite(fraction)) return 0.0D;
        double wrapped = fraction % 1.0D;
        if (wrapped < 0.0D) wrapped += 1.0D;
        return wrapped;
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    private static double clamp(double value, double minimum, double maximum) {
        if (value < minimum) return minimum;
        if (value > maximum) return maximum;
        return value;
    }
}
