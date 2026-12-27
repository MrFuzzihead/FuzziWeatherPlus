package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded tuning for the opt-in M6.3b conservative grid transport and budget ledger.
 *
 * <p>
 * Disabled by default so the legacy semi-Lagrangian grid transport and outputs remain unchanged. When enabled the
 * grid uses a mass-conserving finite-volume flux-form transport for thermal/moisture scalars and maintains an
 * auditable normalized mass, moisture and thermal-energy ledger with explicit boundary fluxes and numerical
 * dissipation. Values are finite and clamped; the ledger is normalized model inventory units per grid area, not a
 * claim of calibrated SI mass/energy.
 * </p>
 */
public final class ConservationConfig {

    public final boolean enabled;
    public final double minNormalizedDensity;
    public final double maxNormalizedDensity;
    public final double closureTolerance;
    public final double dissipationTolerance;

    private ConservationConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.minNormalizedDensity = clamp(finiteOrDefault(builder.minNormalizedDensity, 0.25D), 0.05D, 0.9D);
        double maxDefault = finiteOrDefault(builder.maxNormalizedDensity, 1.75D);
        this.maxNormalizedDensity = clamp(maxDefault, this.minNormalizedDensity + 0.01D, 5.0D);
        this.closureTolerance = clamp(finiteOrDefault(builder.closureTolerance, 1.0E-6D), 1.0E-12D, 1.0E-2D);
        this.dissipationTolerance = clamp(finiteOrDefault(builder.dissipationTolerance, 1.0E-6D), 0.0D, 1.0E-2D);
    }

    public static ConservationConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    public static final class Builder {

        private boolean enabled;
        private double minNormalizedDensity = 0.25D;
        private double maxNormalizedDensity = 1.75D;
        private double closureTolerance = 1.0E-6D;
        private double dissipationTolerance = 1.0E-6D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder minNormalizedDensity(double value) {
            this.minNormalizedDensity = value;
            return this;
        }

        public Builder maxNormalizedDensity(double value) {
            this.maxNormalizedDensity = value;
            return this;
        }

        public Builder closureTolerance(double value) {
            this.closureTolerance = value;
            return this;
        }

        public Builder dissipationTolerance(double value) {
            this.dissipationTolerance = value;
            return this;
        }

        public ConservationConfig build() {
            return new ConservationConfig(this);
        }
    }
}
