package com.mrfuzzihead.fuzziweatherplus.climate;

/** Blends a surface/low-level wind with an upper-level or jet-stream wind. */
public final class LayeredWindSource implements WindSource {

    private final WindSource surface;
    private final WindSource upper;
    private final double upperWeight;

    public LayeredWindSource(WindSource surface, WindSource upper, double upperWeight) {
        if (surface == null) throw new IllegalArgumentException("surface");
        if (upper == null) throw new IllegalArgumentException("upper");
        this.surface = surface;
        this.upper = upper;
        this.upperWeight = clamp01(upperWeight);
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return surface.windXMps(x, z, timeSeconds) * (1.0D - upperWeight)
            + upper.windXMps(x, z, timeSeconds) * upperWeight;
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return surface.windZMps(x, z, timeSeconds) * (1.0D - upperWeight)
            + upper.windZMps(x, z, timeSeconds) * upperWeight;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
