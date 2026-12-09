package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Uniform environment for lifecycle and merge scenarios. */
public final class ConstantStormEnvironment implements StormEnvironment {

    private final double windXMps;
    private final double windZMps;
    private final double moistureSupply;

    public ConstantStormEnvironment(double windXMps, double windZMps, double moistureSupply) {
        this.windXMps = windXMps;
        this.windZMps = windZMps;
        this.moistureSupply = clamp(moistureSupply);
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return windXMps;
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return windZMps;
    }

    @Override
    public double moistureSupplyAt(double x, double z, double timeSeconds) {
        return moistureSupply;
    }

    private static double clamp(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
