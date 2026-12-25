package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded surface-layer, boundary-layer and cap/CIN tuning for the M6.2c atmosphere grid.
 *
 * <p>
 * The model is a design-level single-column boundary-layer parameterization: diurnal solar heating/night cooling,
 * a depth-driven boundary-layer mixing weight, surface moisture exchange toward the background source, friction near
 * the ground, and a CIN/shallow-boundary-layer cap proxy that gates automatic storm initiation. It is not a full
 * surface energy budget or turbulence closure.
 * </p>
 */
public final class BoundaryLayerConfig {

    public final double pblMinMeters;
    public final double pblMaxMeters;
    public final double heatingCPerHour;
    public final double coolingCPerHour;
    public final double moistureFluxPerHour;
    public final double frictionPerHour;
    public final double mixingPerHour;
    public final double cinScaleJPerKg;
    public final double pblSuppressionWeight;
    public final double minInitiationFactor;

    private BoundaryLayerConfig(Builder builder) {
        this.pblMinMeters = clamp(finiteOrDefault(builder.pblMinMeters, 150.0D), 50.0D, 1000.0D);
        this.pblMaxMeters = clamp(finiteOrDefault(builder.pblMaxMeters, 1800.0D), 300.0D, 5000.0D);
        if (this.pblMaxMeters < this.pblMinMeters) {
            throw new IllegalArgumentException("pblMaxMeters must be at least pblMinMeters");
        }
        this.heatingCPerHour = clamp(finiteOrDefault(builder.heatingCPerHour, 2.0D), 0.0D, 20.0D);
        this.coolingCPerHour = clamp(finiteOrDefault(builder.coolingCPerHour, 1.0D), 0.0D, 20.0D);
        this.moistureFluxPerHour = clamp(finiteOrDefault(builder.moistureFluxPerHour, 0.06D), 0.0D, 1.0D);
        this.frictionPerHour = clamp(finiteOrDefault(builder.frictionPerHour, 0.15D), 0.0D, 2.0D);
        this.mixingPerHour = clamp(finiteOrDefault(builder.mixingPerHour, 1.0D), 0.0D, 10.0D);
        this.cinScaleJPerKg = clamp(finiteOrDefault(builder.cinScaleJPerKg, 200.0D), 20.0D, 2000.0D);
        this.pblSuppressionWeight = clamp(finiteOrDefault(builder.pblSuppressionWeight, 0.2D), 0.0D, 1.0D);
        this.minInitiationFactor = clamp(finiteOrDefault(builder.minInitiationFactor, 0.25D), 0.0D, 1.0D);
    }

    public static BoundaryLayerConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    public static final class Builder {

        private double pblMinMeters = 150.0D;
        private double pblMaxMeters = 1800.0D;
        private double heatingCPerHour = 2.0D;
        private double coolingCPerHour = 1.0D;
        private double moistureFluxPerHour = 0.06D;
        private double frictionPerHour = 0.15D;
        private double mixingPerHour = 1.0D;
        private double cinScaleJPerKg = 200.0D;
        private double pblSuppressionWeight = 0.2D;
        private double minInitiationFactor = 0.25D;

        private Builder() {}

        public Builder pblMinMeters(double value) {
            this.pblMinMeters = value;
            return this;
        }

        public Builder pblMaxMeters(double value) {
            this.pblMaxMeters = value;
            return this;
        }

        public Builder heatingCPerHour(double value) {
            this.heatingCPerHour = value;
            return this;
        }

        public Builder coolingCPerHour(double value) {
            this.coolingCPerHour = value;
            return this;
        }

        public Builder moistureFluxPerHour(double value) {
            this.moistureFluxPerHour = value;
            return this;
        }

        public Builder frictionPerHour(double value) {
            this.frictionPerHour = value;
            return this;
        }

        public Builder mixingPerHour(double value) {
            this.mixingPerHour = value;
            return this;
        }

        public Builder cinScaleJPerKg(double value) {
            this.cinScaleJPerKg = value;
            return this;
        }

        public Builder pblSuppressionWeight(double value) {
            this.pblSuppressionWeight = value;
            return this;
        }

        public Builder minInitiationFactor(double value) {
            this.minInitiationFactor = value;
            return this;
        }

        public BoundaryLayerConfig build() {
            return new BoundaryLayerConfig(this);
        }
    }
}
