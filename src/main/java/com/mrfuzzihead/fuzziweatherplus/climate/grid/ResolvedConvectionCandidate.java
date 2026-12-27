package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Immutable deterministic resolved-convection initiation candidate produced from a grid cell. */
public final class ResolvedConvectionCandidate {

    public final int cellX;
    public final int cellZ;
    public final double x;
    public final double z;
    public final double score01;
    public final double capeJPerKg;
    public final double cinJPerKg;
    public final double convergence01;
    public final double moistureFluxConvergence01;
    public final double moisture01;
    public final double lift01;
    public final double consumeMoisture01;
    public final double consumeEnergyC;

    public ResolvedConvectionCandidate(int cellX, int cellZ, double x, double z, double score01, double capeJPerKg,
        double cinJPerKg, double convergence01, double moistureFluxConvergence01, double moisture01, double lift01,
        double consumeMoisture01, double consumeEnergyC) {
        this.cellX = cellX;
        this.cellZ = cellZ;
        this.x = finite(x);
        this.z = finite(z);
        this.score01 = clamp01(score01);
        this.capeJPerKg = nonNegative(capeJPerKg);
        this.cinJPerKg = finite(cinJPerKg);
        this.convergence01 = clamp01(convergence01);
        this.moistureFluxConvergence01 = clamp01(moistureFluxConvergence01);
        this.moisture01 = clamp01(moisture01);
        this.lift01 = clamp01(lift01);
        this.consumeMoisture01 = clamp01(consumeMoisture01);
        this.consumeEnergyC = nonNegative(consumeEnergyC);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    private static double nonNegative(double value) {
        return Double.isFinite(value) && value > 0.0D ? value : 0.0D;
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }
}
