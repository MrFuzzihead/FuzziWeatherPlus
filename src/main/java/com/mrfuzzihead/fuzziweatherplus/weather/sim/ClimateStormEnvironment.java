package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.MoistureGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

/**
 * Adapter that makes the pure climate provider satisfy the storm environment contract. Storm methods receive
 * simulated weather time; climate uses the world time supplied by the adapter.
 */
public final class ClimateStormEnvironment implements StormEnvironment {

    private final ClimateProvider provider;
    private final WindSource windSource;
    private final WorldTimeSupplier worldTime;
    private final MoistureGrid moistureSink;

    public ClimateStormEnvironment(ClimateProvider provider, WindSource windSource, WorldTimeSupplier worldTime) {
        this(provider, windSource, worldTime, null);
    }

    public ClimateStormEnvironment(ClimateProvider provider, WindSource windSource, WorldTimeSupplier worldTime,
        MoistureGrid moistureSink) {
        this.provider = provider;
        this.windSource = windSource;
        this.worldTime = worldTime;
        this.moistureSink = moistureSink;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return provider.sample(x, z, worldTime.nowTicks()).windXMps;
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return provider.sample(x, z, worldTime.nowTicks()).windZMps;
    }

    @Override
    public double moistureSupplyAt(double x, double z, double timeSeconds) {
        return 0.15D + provider.sample(x, z, worldTime.nowTicks()).relativeHumidity * 0.8D;
    }

    @Override
    public double temperatureAt(double x, double z, double timeSeconds) {
        return provider.sample(x, z, worldTime.nowTicks()).normalizedTemperature;
    }

    @Override
    public double instabilityAt(double x, double z, double timeSeconds) {
        return provider.sample(x, z, worldTime.nowTicks()).instability01;
    }

    @Override
    public double frontLiftAt(double x, double z, double timeSeconds) {
        return provider.sample(x, z, worldTime.nowTicks()).lift01;
    }

    @Override
    public void consumeMoistureAt(double x, double z, double timeSeconds, double amount) {
        if (moistureSink != null) moistureSink.consume(x, z, amount);
    }

    public ClimateSample climateAt(double x, double z) {
        return provider.sample(x, z, worldTime.nowTicks());
    }

    public interface WorldTimeSupplier {

        long nowTicks();
    }
}
