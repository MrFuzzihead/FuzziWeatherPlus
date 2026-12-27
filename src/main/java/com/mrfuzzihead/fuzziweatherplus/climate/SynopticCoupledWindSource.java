package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Adds the bounded baroclinic thermal-wind feedback to a base wind field. Used only when
 * {@link SynopticDynamicsConfig#enabled} is true; disabled configurations never wrap the legacy wind source.
 */
public final class SynopticCoupledWindSource implements WindSource {

    private final WindSource delegate;
    private final FrontField fronts;
    private final BaroclinicModel model;

    public SynopticCoupledWindSource(WindSource delegate, FrontField fronts, BaroclinicModel model) {
        if (delegate == null) throw new IllegalArgumentException("delegate");
        if (model == null) throw new IllegalArgumentException("model");
        this.delegate = delegate;
        this.fronts = fronts;
        this.model = model;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        double base = delegate.windXMps(x, z, timeSeconds);
        if (!Double.isFinite(base)) base = 0.0D;
        double thermal = model.thermalWindXMps(fronts, x, z);
        double cap = model.config().maxThermalWindMps;
        return clamp(base + thermal, base - cap - 1.0E-9D, base + cap + 1.0E-9D);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        double base = delegate.windZMps(x, z, timeSeconds);
        if (!Double.isFinite(base)) base = 0.0D;
        double thermal = model.thermalWindZMps(fronts, x, z);
        double cap = model.config().maxThermalWindMps;
        return clamp(base + thermal, base - cap - 1.0E-9D, base + cap + 1.0E-9D);
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return 0.0D;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
