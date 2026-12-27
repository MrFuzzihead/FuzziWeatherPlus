package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Immutable per-column resolved-convection diagnostics. */
public final class ResolvedConvectionDiagnostics {

    public final boolean enabled;
    public final double capeJPerKg;
    public final double cinJPerKg;
    public final double convergence01;
    public final double moistureFluxConvergence01;
    public final double moisture01;
    public final double lift01;
    public final double score01;
    public final boolean triggerable;

    ResolvedConvectionDiagnostics(boolean enabled, double capeJPerKg, double cinJPerKg, double convergence01,
        double moistureFluxConvergence01, double moisture01, double lift01, double score01, boolean triggerable) {
        this.enabled = enabled;
        this.capeJPerKg = finite(capeJPerKg);
        this.cinJPerKg = finite(cinJPerKg);
        this.convergence01 = clamp01(convergence01);
        this.moistureFluxConvergence01 = clamp01(moistureFluxConvergence01);
        this.moisture01 = clamp01(moisture01);
        this.lift01 = clamp01(lift01);
        this.score01 = clamp01(score01);
        this.triggerable = triggerable;
    }

    public static ResolvedConvectionDiagnostics disabled(double capeJPerKg, double cinJPerKg) {
        return new ResolvedConvectionDiagnostics(false, capeJPerKg, cinJPerKg, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, false);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }
}
