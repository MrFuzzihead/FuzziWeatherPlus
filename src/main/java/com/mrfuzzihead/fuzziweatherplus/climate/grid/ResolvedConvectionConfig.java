package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded tuning for opt-in M6.3b resolved-convection initiation.
 *
 * <p>
 * Disabled by default so the legacy timer/candidate storm-spawn selector remains unchanged. When enabled,
 * deterministic storm initiation candidates are derived from grid CAPE/CIN, low-level convergence, moisture flux
 * convergence, moisture and lift, and each spawned storm consumes grid moisture/thermal energy with a ledger handoff.
 * </p>
 */
public final class ResolvedConvectionConfig {

    public final boolean enabled;
    public final double minCapeJPerKg;
    public final double maxCinJPerKg;
    public final double minConvergence01;
    public final double minMoistureFluxConvergence01;
    public final double minMoisture01;
    public final double minLift01;
    public final double minScore01;
    public final double evaluationIntervalSeconds;
    public final int maxCandidatesPerEvaluation;
    public final int maxTriggersPerStep;
    public final double cooldownSeconds;
    public final double consumeMoisture01;
    public final double consumeEnergyC;

    private ResolvedConvectionConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.minCapeJPerKg = clamp(finiteOrDefault(builder.minCapeJPerKg, 600.0D), 0.0D, 6000.0D);
        this.maxCinJPerKg = clamp(finiteOrDefault(builder.maxCinJPerKg, 100.0D), 0.0D, 2000.0D);
        this.minConvergence01 = clamp(finiteOrDefault(builder.minConvergence01, 0.15D), 0.0D, 1.0D);
        this.minMoistureFluxConvergence01 = clamp(
            finiteOrDefault(builder.minMoistureFluxConvergence01, 0.10D),
            0.0D,
            1.0D);
        this.minMoisture01 = clamp(finiteOrDefault(builder.minMoisture01, 0.50D), 0.0D, 1.0D);
        this.minLift01 = clamp(finiteOrDefault(builder.minLift01, 0.05D), 0.0D, 1.0D);
        this.minScore01 = clamp(finiteOrDefault(builder.minScore01, 0.30D), 0.0D, 1.0D);
        this.evaluationIntervalSeconds = clamp(finiteOrDefault(builder.evaluationIntervalSeconds, 5.0D), 0.0D, 120.0D);
        this.maxCandidatesPerEvaluation = clampInt(builder.maxCandidatesPerEvaluation, 1, 32);
        this.maxTriggersPerStep = clampInt(builder.maxTriggersPerStep, 1, 8);
        this.cooldownSeconds = clamp(finiteOrDefault(builder.cooldownSeconds, 60.0D), 0.0D, 3600.0D);
        this.consumeMoisture01 = clamp(finiteOrDefault(builder.consumeMoisture01, 0.08D), 0.0D, 1.0D);
        this.consumeEnergyC = clamp(finiteOrDefault(builder.consumeEnergyC, 0.4D), 0.0D, 20.0D);
    }

    public static ResolvedConvectionConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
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
        private double minCapeJPerKg = 600.0D;
        private double maxCinJPerKg = 100.0D;
        private double minConvergence01 = 0.15D;
        private double minMoistureFluxConvergence01 = 0.10D;
        private double minMoisture01 = 0.50D;
        private double minLift01 = 0.05D;
        private double minScore01 = 0.30D;
        private double evaluationIntervalSeconds = 5.0D;
        private int maxCandidatesPerEvaluation = 8;
        private int maxTriggersPerStep = 2;
        private double cooldownSeconds = 60.0D;
        private double consumeMoisture01 = 0.08D;
        private double consumeEnergyC = 0.4D;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder minCapeJPerKg(double value) {
            this.minCapeJPerKg = value;
            return this;
        }

        public Builder maxCinJPerKg(double value) {
            this.maxCinJPerKg = value;
            return this;
        }

        public Builder minConvergence01(double value) {
            this.minConvergence01 = value;
            return this;
        }

        public Builder minMoistureFluxConvergence01(double value) {
            this.minMoistureFluxConvergence01 = value;
            return this;
        }

        public Builder minMoisture01(double value) {
            this.minMoisture01 = value;
            return this;
        }

        public Builder minLift01(double value) {
            this.minLift01 = value;
            return this;
        }

        public Builder minScore01(double value) {
            this.minScore01 = value;
            return this;
        }

        public Builder evaluationIntervalSeconds(double value) {
            this.evaluationIntervalSeconds = value;
            return this;
        }

        public Builder maxCandidatesPerEvaluation(int value) {
            this.maxCandidatesPerEvaluation = value;
            return this;
        }

        public Builder maxTriggersPerStep(int value) {
            this.maxTriggersPerStep = value;
            return this;
        }

        public Builder cooldownSeconds(double value) {
            this.cooldownSeconds = value;
            return this;
        }

        public Builder consumeMoisture01(double value) {
            this.consumeMoisture01 = value;
            return this;
        }

        public Builder consumeEnergyC(double value) {
            this.consumeEnergyC = value;
            return this;
        }

        public ResolvedConvectionConfig build() {
            return new ResolvedConvectionConfig(this);
        }
    }
}
