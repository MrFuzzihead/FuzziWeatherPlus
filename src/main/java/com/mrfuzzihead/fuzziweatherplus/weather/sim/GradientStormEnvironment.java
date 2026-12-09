package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Simple spatially/temporally varying environment for the trace lab. It is not a climate model; it exists so
 * storms in different places do not all move with exactly the same velocity and can actually converge.
 */
public final class GradientStormEnvironment implements StormEnvironment {

    private final double baseWindXMps;
    private final double baseWindZMps;
    private final double windAmplitudeMps;
    private final double windLengthScale;
    private final double windTimeScale;
    private final double baseMoisture;
    private final double moistureAmplitude;
    private final double temperature;

    public GradientStormEnvironment(double baseWindXMps, double baseWindZMps, double windAmplitudeMps,
        double windLengthScale, double windTimeScale, double baseMoisture, double moistureAmplitude) {
        this(
            baseWindXMps,
            baseWindZMps,
            windAmplitudeMps,
            windLengthScale,
            windTimeScale,
            baseMoisture,
            moistureAmplitude,
            0.5D);
    }

    public GradientStormEnvironment(double baseWindXMps, double baseWindZMps, double windAmplitudeMps,
        double windLengthScale, double windTimeScale, double baseMoisture, double moistureAmplitude,
        double temperature) {
        this.baseWindXMps = baseWindXMps;
        this.baseWindZMps = baseWindZMps;
        this.windAmplitudeMps = windAmplitudeMps;
        this.windLengthScale = Math.max(1.0D, windLengthScale);
        this.windTimeScale = Math.max(1.0D, windTimeScale);
        this.baseMoisture = clamp(baseMoisture);
        this.moistureAmplitude = Math.max(0.0D, moistureAmplitude);
        this.temperature = clamp(temperature);
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return baseWindXMps + windAmplitudeMps * Math.sin((x + z) / windLengthScale + timeSeconds / windTimeScale);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return baseWindZMps
            + windAmplitudeMps * Math.cos((x - z) / (windLengthScale * 0.7D) + timeSeconds / (windTimeScale * 0.8D));
    }

    @Override
    public double moistureSupplyAt(double x, double z, double timeSeconds) {
        return clamp(baseMoisture + moistureAmplitude * Math.sin((x - z) / (windLengthScale * 1.3D)));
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
