package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * First pressure/jet coupling: the upper jet is blended over a surface wind and strengthened near low-pressure
 * anomalies. This is a design coupling, not a primitive-equation derivation.
 */
public final class PressureJetWindSource implements WindSource {

    private final WindSource surface;
    private final JetStreamWindSource jet;
    private final PressureSource pressure;
    private final double upperWeight;
    private final double lowPressureBoost;
    private final double maxWindMps;

    public PressureJetWindSource(PressureSource pressure, WindSource surface, JetStreamWindSource jet,
        double upperWeight, double lowPressureBoost, double maxWindMps) {
        if (pressure == null) throw new IllegalArgumentException("pressure");
        if (surface == null) throw new IllegalArgumentException("surface");
        if (jet == null) throw new IllegalArgumentException("jet");
        if (maxWindMps <= 0.0D) throw new IllegalArgumentException("maxWindMps must be positive");
        this.pressure = pressure;
        this.surface = surface;
        this.jet = jet;
        this.upperWeight = clamp01(upperWeight);
        this.lowPressureBoost = Math.max(0.0D, lowPressureBoost);
        this.maxWindMps = maxWindMps;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        double lowPressure = lowPressureFactor(x, z, timeSeconds);
        double upper = jet.windXMps(x, z, timeSeconds) * (1.0D + lowPressureBoost * lowPressure);
        return cap(surface.windXMps(x, z, timeSeconds) * (1.0D - upperWeight) + upper * upperWeight);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        double lowPressure = lowPressureFactor(x, z, timeSeconds);
        double upper = jet.windZMps(x, z, timeSeconds) * (1.0D + lowPressureBoost * lowPressure);
        return cap(surface.windZMps(x, z, timeSeconds) * (1.0D - upperWeight) + upper * upperWeight);
    }

    private double lowPressureFactor(double x, double z, double timeSeconds) {
        double offset = pressure.pressureOffsetHpa(x, z, timeSeconds);
        return clamp01(-offset / 20.0D);
    }

    private double cap(double value) {
        if (value > maxWindMps) return maxWindMps;
        if (value < -maxWindMps) return -maxWindMps;
        return value;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
