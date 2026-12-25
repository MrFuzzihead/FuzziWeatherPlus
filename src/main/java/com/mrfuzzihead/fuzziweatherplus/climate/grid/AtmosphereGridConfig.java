package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded tuning for the M6.2c multi-level atmosphere grid.
 *
 * <p>
 * The grid is opt-in. {@link #defaults()} has {@code enabled=false} so existing M2-M6.2b behavior and tests use the
 * legacy analytic path. All values are finite and clamped to safe ranges; the grid has hard horizontal and vertical
 * limits and performs a bounded number of advection substeps per update.
 * </p>
 */
public final class AtmosphereGridConfig {

    public static final int DEFAULT_WIDTH_CELLS = 32;
    public static final int DEFAULT_HEIGHT_CELLS = 32;
    public static final int LEVEL_COUNT = 8;
    public static final int MAX_CELLS_PER_AXIS = 64;
    public static final double[] LEVEL_HEIGHTS_AGL_METERS = { 0.0D, 200.0D, 500.0D, 1000.0D, 2000.0D, 3500.0D, 6000.0D,
        9000.0D };

    public final boolean enabled;
    public final int widthCells;
    public final int heightCells;
    public final double cellSizeMeters;
    public final double updateIntervalSeconds;
    public final int maxAdvectionSubsteps;
    public final double maxWindMps;
    public final double maxVerticalMps;
    public final double maxPressurePerturbHpa;
    public final double recoverySeconds;
    public final double cloudDecaySeconds;
    public final double moistureRelaxSeconds;
    public final double diffusionM2PerSec;
    public final double frontogenesisGain;
    public final double frontogenesisMaxCPerUpdate;
    public final double frontLiftGain;
    public final double jetLiftGain;
    public final double jetVerticalMps;
    public final double thermalWindCoupling;
    public final double pressureSteering;
    public final double pressureSteerMaxMps;
    public final double stormCoolingCPerSec;
    public final double stormDowndraftMps;
    public final double stormEvapFraction;
    public final double stormColdPoolRelaxSeconds;
    public final double stormFeedbackRadiusFactor;
    public final int stormFeedbackMax;

    private AtmosphereGridConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.widthCells = clampInt(builder.widthCells, 8, MAX_CELLS_PER_AXIS);
        this.heightCells = clampInt(builder.heightCells, 8, MAX_CELLS_PER_AXIS);
        this.cellSizeMeters = clamp(finiteOrDefault(builder.cellSizeMeters, 128.0D), 32.0D, 512.0D);
        this.updateIntervalSeconds = clamp(finiteOrDefault(builder.updateIntervalSeconds, 5.0D), 1.0D, 60.0D);
        this.maxAdvectionSubsteps = clampInt(builder.maxAdvectionSubsteps, 1, 8);
        this.maxWindMps = clamp(finiteOrDefault(builder.maxWindMps, 120.0D), 10.0D, 200.0D);
        this.maxVerticalMps = clamp(finiteOrDefault(builder.maxVerticalMps, 12.0D), 0.5D, 40.0D);
        this.maxPressurePerturbHpa = clamp(finiteOrDefault(builder.maxPressurePerturbHpa, 60.0D), 5.0D, 200.0D);
        this.recoverySeconds = clamp(finiteOrDefault(builder.recoverySeconds, 1800.0D), 30.0D, 86400.0D);
        this.cloudDecaySeconds = clamp(finiteOrDefault(builder.cloudDecaySeconds, 180.0D), 10.0D, 3600.0D);
        this.moistureRelaxSeconds = clamp(finiteOrDefault(builder.moistureRelaxSeconds, 900.0D), 30.0D, 86400.0D);
        this.diffusionM2PerSec = clamp(finiteOrDefault(builder.diffusionM2PerSec, 500.0D), 0.0D, 20000.0D);
        this.frontogenesisGain = clamp(finiteOrDefault(builder.frontogenesisGain, 1.0D), 0.0D, 5.0D);
        this.frontogenesisMaxCPerUpdate = clamp(finiteOrDefault(builder.frontogenesisMaxCPerUpdate, 0.5D), 0.0D, 5.0D);
        this.frontLiftGain = clamp(finiteOrDefault(builder.frontLiftGain, 1.0D), 0.0D, 3.0D);
        this.jetLiftGain = clamp(finiteOrDefault(builder.jetLiftGain, 1.0D), 0.0D, 3.0D);
        this.jetVerticalMps = clamp(finiteOrDefault(builder.jetVerticalMps, 4.0D), 0.0D, 20.0D);
        this.thermalWindCoupling = clamp(finiteOrDefault(builder.thermalWindCoupling, 0.15D), 0.0D, 0.5D);
        this.pressureSteering = clamp(finiteOrDefault(builder.pressureSteering, 0.35D), 0.0D, 1.0D);
        this.pressureSteerMaxMps = clamp(finiteOrDefault(builder.pressureSteerMaxMps, 25.0D), 0.0D, 80.0D);
        this.stormCoolingCPerSec = clamp(finiteOrDefault(builder.stormCoolingCPerSec, 0.02D), 0.0D, 0.2D);
        this.stormDowndraftMps = clamp(finiteOrDefault(builder.stormDowndraftMps, 20.0D), 0.0D, 50.0D);
        this.stormEvapFraction = clamp(finiteOrDefault(builder.stormEvapFraction, 0.15D), 0.0D, 1.0D);
        this.stormColdPoolRelaxSeconds = clamp(
            finiteOrDefault(builder.stormColdPoolRelaxSeconds, 600.0D),
            30.0D,
            86400.0D);
        this.stormFeedbackRadiusFactor = clamp(finiteOrDefault(builder.stormFeedbackRadiusFactor, 1.25D), 1.0D, 2.0D);
        this.stormFeedbackMax = clampInt(builder.stormFeedbackMax, 1, 32);
    }

    public static AtmosphereGridConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public int extentCellsX() {
        return widthCells;
    }

    public int extentCellsZ() {
        return heightCells;
    }

    public double extentMetersX() {
        return widthCells * cellSizeMeters;
    }

    public double extentMetersZ() {
        return heightCells * cellSizeMeters;
    }

    public int columnCount() {
        return widthCells * heightCells;
    }

    public int pointCount() {
        return widthCells * heightCells * LEVEL_COUNT;
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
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

        private boolean enabled;
        private int widthCells = DEFAULT_WIDTH_CELLS;
        private int heightCells = DEFAULT_HEIGHT_CELLS;
        private double cellSizeMeters = 128.0D;
        private double updateIntervalSeconds = 5.0D;
        private int maxAdvectionSubsteps = 4;
        private double maxWindMps = 120.0D;
        private double maxVerticalMps = 12.0D;
        private double maxPressurePerturbHpa = 60.0D;
        private double recoverySeconds = 1800.0D;
        private double cloudDecaySeconds = 180.0D;
        private double moistureRelaxSeconds = 900.0D;
        private double diffusionM2PerSec = 500.0D;
        private double frontogenesisGain = 1.0D;
        private double frontogenesisMaxCPerUpdate = 0.5D;
        private double frontLiftGain = 1.0D;
        private double jetLiftGain = 1.0D;
        private double jetVerticalMps = 4.0D;
        private double thermalWindCoupling = 0.15D;
        private double pressureSteering = 0.35D;
        private double pressureSteerMaxMps = 25.0D;
        private double stormCoolingCPerSec = 0.02D;
        private double stormDowndraftMps = 20.0D;
        private double stormEvapFraction = 0.15D;
        private double stormColdPoolRelaxSeconds = 600.0D;
        private double stormFeedbackRadiusFactor = 1.25D;
        private int stormFeedbackMax = 16;

        private Builder() {}

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder widthCells(int value) {
            this.widthCells = value;
            return this;
        }

        public Builder heightCells(int value) {
            this.heightCells = value;
            return this;
        }

        public Builder cellSizeMeters(double value) {
            this.cellSizeMeters = value;
            return this;
        }

        public Builder updateIntervalSeconds(double value) {
            this.updateIntervalSeconds = value;
            return this;
        }

        public Builder maxAdvectionSubsteps(int value) {
            this.maxAdvectionSubsteps = value;
            return this;
        }

        public Builder maxWindMps(double value) {
            this.maxWindMps = value;
            return this;
        }

        public Builder maxVerticalMps(double value) {
            this.maxVerticalMps = value;
            return this;
        }

        public Builder maxPressurePerturbHpa(double value) {
            this.maxPressurePerturbHpa = value;
            return this;
        }

        public Builder recoverySeconds(double value) {
            this.recoverySeconds = value;
            return this;
        }

        public Builder cloudDecaySeconds(double value) {
            this.cloudDecaySeconds = value;
            return this;
        }

        public Builder moistureRelaxSeconds(double value) {
            this.moistureRelaxSeconds = value;
            return this;
        }

        public Builder diffusionM2PerSec(double value) {
            this.diffusionM2PerSec = value;
            return this;
        }

        public Builder frontogenesisGain(double value) {
            this.frontogenesisGain = value;
            return this;
        }

        public Builder frontogenesisMaxCPerUpdate(double value) {
            this.frontogenesisMaxCPerUpdate = value;
            return this;
        }

        public Builder frontLiftGain(double value) {
            this.frontLiftGain = value;
            return this;
        }

        public Builder jetLiftGain(double value) {
            this.jetLiftGain = value;
            return this;
        }

        public Builder jetVerticalMps(double value) {
            this.jetVerticalMps = value;
            return this;
        }

        public Builder thermalWindCoupling(double value) {
            this.thermalWindCoupling = value;
            return this;
        }

        public Builder pressureSteering(double value) {
            this.pressureSteering = value;
            return this;
        }

        public Builder pressureSteerMaxMps(double value) {
            this.pressureSteerMaxMps = value;
            return this;
        }

        public Builder stormCoolingCPerSec(double value) {
            this.stormCoolingCPerSec = value;
            return this;
        }

        public Builder stormDowndraftMps(double value) {
            this.stormDowndraftMps = value;
            return this;
        }

        public Builder stormEvapFraction(double value) {
            this.stormEvapFraction = value;
            return this;
        }

        public Builder stormColdPoolRelaxSeconds(double value) {
            this.stormColdPoolRelaxSeconds = value;
            return this;
        }

        public Builder stormFeedbackRadiusFactor(double value) {
            this.stormFeedbackRadiusFactor = value;
            return this;
        }

        public Builder stormFeedbackMax(int value) {
            this.stormFeedbackMax = value;
            return this;
        }

        public AtmosphereGridConfig build() {
            return new AtmosphereGridConfig(this);
        }
    }
}
