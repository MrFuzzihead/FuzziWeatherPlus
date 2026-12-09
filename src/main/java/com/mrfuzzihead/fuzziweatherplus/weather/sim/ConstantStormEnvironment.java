package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Uniform environment for lifecycle and merge scenarios. */
public final class ConstantStormEnvironment implements StormEnvironment {

    private final double windXMps;
    private final double windZMps;
    private final double moistureSupply;
    private final double temperature;

    public ConstantStormEnvironment(double windXMps, double windZMps, double moistureSupply) {
        this(windXMps, windZMps, moistureSupply, 0.5D);
    }

    public ConstantStormEnvironment(double windXMps, double windZMps, double moistureSupply, double temperature) {
        this.windXMps = windXMps;
        this.windZMps = windZMps;
        this.moistureSupply = clamp(moistureSupply);
        this.temperature = clamp(temperature);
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

    @Override
    public double temperatureAt(double x, double z, double timeSeconds) {
        return temperature;
    }

    private static double clamp(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
