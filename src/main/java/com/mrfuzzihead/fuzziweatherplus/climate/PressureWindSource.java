package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Geostrophic pressure-gradient wind approximation over a {@link PressureSource}.
 *
 * <p>
 * This is a deliberately small step: pressure gradients produce a rotating wind tendency around highs/lows.
 * It is not a primitive-equation solver, does not know latitude yet, and remains pure core.
 * </p>
 */
public final class PressureWindSource implements WindSource {

    private final PressureSource pressureSource;
    private final WindSource baseWind;
    private final double sampleStepMeters;
    private final double coriolisParameter;
    private final double airDensityKgPerM3;
    private final double maxWindMps;

    public PressureWindSource(PressureSource pressureSource) {
        this(pressureSource, null);
    }

    public PressureWindSource(PressureSource pressureSource, WindSource baseWind) {
        this(pressureSource, baseWind, 32.0D, 1.0E-4D, 1.2D, 40.0D);
    }

    public PressureWindSource(PressureSource pressureSource, WindSource baseWind, double sampleStepMeters,
        double coriolisParameter, double airDensityKgPerM3, double maxWindMps) {
        if (pressureSource == null) throw new IllegalArgumentException("pressureSource");
        if (sampleStepMeters <= 0.0D) throw new IllegalArgumentException("sampleStepMeters must be positive");
        if (coriolisParameter == 0.0D) throw new IllegalArgumentException("coriolisParameter must be non-zero");
        if (airDensityKgPerM3 <= 0.0D) throw new IllegalArgumentException("airDensityKgPerM3 must be positive");
        if (maxWindMps <= 0.0D) throw new IllegalArgumentException("maxWindMps must be positive");
        this.pressureSource = pressureSource;
        this.baseWind = baseWind;
        this.sampleStepMeters = sampleStepMeters;
        this.coriolisParameter = coriolisParameter;
        this.airDensityKgPerM3 = airDensityKgPerM3;
        this.maxWindMps = maxWindMps;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        double gradient = gradient(x, z, timeSeconds, false);
        // pressure in hPa -> Pa, then geostrophic u = -(1 / rho f) dp/dz
        double geostrophic = -gradient * 100.0D / (airDensityKgPerM3 * coriolisParameter);
        return cap(baseWind == null ? 0.0D : baseWind.windXMps(x, z, timeSeconds), geostrophic);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        double gradient = gradient(x, z, timeSeconds, true);
        // v = +(1 / rho f) dp/dx
        double geostrophic = gradient * 100.0D / (airDensityKgPerM3 * coriolisParameter);
        return cap(baseWind == null ? 0.0D : baseWind.windZMps(x, z, timeSeconds), geostrophic);
    }

    /** East-west gradient when {@code xAxis}; north-south gradient otherwise. */
    private double gradient(double x, double z, double timeSeconds, boolean xAxis) {
        double east = pressureSource.pressureOffsetHpa(x + sampleStepMeters, z, timeSeconds);
        double west = pressureSource.pressureOffsetHpa(x - sampleStepMeters, z, timeSeconds);
        double north = pressureSource.pressureOffsetHpa(x, z + sampleStepMeters, timeSeconds);
        double south = pressureSource.pressureOffsetHpa(x, z - sampleStepMeters, timeSeconds);
        double dx = (east - west) / (2.0D * sampleStepMeters);
        double dz = (north - south) / (2.0D * sampleStepMeters);
        return xAxis ? dx : dz;
    }

    private double cap(double base, double anomaly) {
        double total = base + anomaly;
        if (total > maxWindMps) return maxWindMps;
        if (total < -maxWindMps) return -maxWindMps;
        return total;
    }
}
