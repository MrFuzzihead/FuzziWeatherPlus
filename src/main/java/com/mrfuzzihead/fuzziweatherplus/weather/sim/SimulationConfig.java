package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Prototype tuning. Every value is a DESIGN choice unless it came straight from the lifecycle profiles; the
 * source-backed values live in {@link StormProfile} and {@code docs/meteorology/}.
 *
 * <p>
 * The production-facing values are mapped from Forge config by
 * {@link com.mrfuzzihead.fuzziweatherplus.Config#simulationConfig()}. The builder is also used directly by the headless
 * tests and trace lab. The human-readable catalogue, effects, units and tuning recipes live in
 * {@code docs/CONFIGURATION.md}.
 * </p>
 */
public final class SimulationConfig {

    /** Platform cadence: one 20 TPS game tick is 0.05 real seconds. */
    public static final double SECONDS_PER_GAME_TICK = 1.0D / 20.0D;

    private final double secondsPerTick;
    private final double motionScale;
    private final double maxMotionBlocksPerSecond;
    private final double moistureRelaxationSeconds;
    private final double moistureConsumptionFactor;
    private final double coreFraction;
    private final double mergeContactFraction;
    private final int maxStorms;
    private final double spawnIntervalSeconds;
    private final double initialSpawnDelaySeconds;
    private final double spawnRadiusBlocks;
    private final double spawnSeparationFactor;
    private final double maxStepSeconds;
    private final boolean autoSpawn;
    private final double simulationRadiusBlocks;
    private final double despawnRadiusBlocks;
    private final double offscreenDespawnSeconds;
    private final StormProfile singleCellProfile;
    private final boolean supercellDynamicsEnabled;
    private final double kinematicsRefreshSeconds;
    private final double bunkersDeviationMps;
    private final double maxMesocycloneRadiusMeters;
    private final int maxSplitGeneration;
    private final double splitCooldownSeconds;
    private final int maxSplitsPerStorm;
    private final double splitSeparationMarginBlocks;

    private SimulationConfig(Builder builder) {
        this.secondsPerTick = builder.secondsPerTick;
        this.motionScale = builder.motionScale;
        this.maxMotionBlocksPerSecond = builder.maxMotionBlocksPerSecond;
        this.moistureRelaxationSeconds = builder.moistureRelaxationSeconds;
        this.moistureConsumptionFactor = builder.moistureConsumptionFactor;
        this.coreFraction = builder.coreFraction;
        this.mergeContactFraction = builder.mergeContactFraction;
        this.maxStorms = builder.maxStorms;
        this.spawnIntervalSeconds = builder.spawnIntervalSeconds;
        this.initialSpawnDelaySeconds = builder.initialSpawnDelaySeconds;
        this.spawnRadiusBlocks = builder.spawnRadiusBlocks;
        this.spawnSeparationFactor = builder.spawnSeparationFactor;
        this.maxStepSeconds = builder.maxStepSeconds;
        this.autoSpawn = builder.autoSpawn;
        this.simulationRadiusBlocks = builder.simulationRadiusBlocks;
        this.despawnRadiusBlocks = builder.despawnRadiusBlocks;
        this.offscreenDespawnSeconds = builder.offscreenDespawnSeconds;
        this.singleCellProfile = builder.singleCellProfile;
        this.supercellDynamicsEnabled = builder.supercellDynamicsEnabled;
        this.kinematicsRefreshSeconds = builder.kinematicsRefreshSeconds;
        this.bunkersDeviationMps = builder.bunkersDeviationMps;
        this.maxMesocycloneRadiusMeters = builder.maxMesocycloneRadiusMeters;
        this.maxSplitGeneration = builder.maxSplitGeneration;
        this.splitCooldownSeconds = builder.splitCooldownSeconds;
        this.maxSplitsPerStorm = builder.maxSplitsPerStorm;
        this.splitSeparationMarginBlocks = builder.splitSeparationMarginBlocks;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static SimulationConfig defaults() {
        return builder().build();
    }

    public double secondsPerTick() {
        return secondsPerTick;
    }

    public double motionScale() {
        return motionScale;
    }

    public double maxMotionBlocksPerSecond() {
        return maxMotionBlocksPerSecond;
    }

    public double moistureRelaxationSeconds() {
        return moistureRelaxationSeconds;
    }

    public double moistureConsumptionFactor() {
        return moistureConsumptionFactor;
    }

    public double coreFraction() {
        return coreFraction;
    }

    public double mergeContactFraction() {
        return mergeContactFraction;
    }

    public int maxStorms() {
        return maxStorms;
    }

    public double spawnIntervalSeconds() {
        return spawnIntervalSeconds;
    }

    public double initialSpawnDelaySeconds() {
        return initialSpawnDelaySeconds;
    }

    public double spawnRadiusBlocks() {
        return spawnRadiusBlocks;
    }

    public double spawnSeparationFactor() {
        return spawnSeparationFactor;
    }

    public double maxStepSeconds() {
        return maxStepSeconds;
    }

    public boolean autoSpawn() {
        return autoSpawn;
    }

    public double simulationRadiusBlocks() {
        return simulationRadiusBlocks;
    }

    public double despawnRadiusBlocks() {
        return despawnRadiusBlocks;
    }

    public double offscreenDespawnSeconds() {
        return offscreenDespawnSeconds;
    }

    public StormProfile singleCellProfile() {
        return singleCellProfile;
    }

    public boolean supercellDynamicsEnabled() {
        return supercellDynamicsEnabled;
    }

    public double kinematicsRefreshSeconds() {
        return kinematicsRefreshSeconds;
    }

    public double bunkersDeviationMps() {
        return bunkersDeviationMps;
    }

    public double maxMesocycloneRadiusMeters() {
        return maxMesocycloneRadiusMeters;
    }

    public int maxSplitGeneration() {
        return maxSplitGeneration;
    }

    public double splitCooldownSeconds() {
        return splitCooldownSeconds;
    }

    public int maxSplitsPerStorm() {
        return maxSplitsPerStorm;
    }

    public double splitSeparationMarginBlocks() {
        return splitSeparationMarginBlocks;
    }

    public StormProfile profileForMode(StormMode mode) {
        if (mode == StormMode.SINGLE_CELL) return singleCellProfile;
        return StormProfile.forMode(mode);
    }

    public static final class Builder {

        private double secondsPerTick = SECONDS_PER_GAME_TICK;
        private double motionScale = 0.15D;
        private double maxMotionBlocksPerSecond = 3.0D;
        private double moistureRelaxationSeconds = 600.0D;
        private double moistureConsumptionFactor = 0.8D;
        private double coreFraction = 0.55D;
        private double mergeContactFraction = 0.5D;
        private int maxStorms = 12;
        private double spawnIntervalSeconds = 300.0D;
        private double initialSpawnDelaySeconds = 0.0D;
        private double spawnRadiusBlocks = 512.0D;
        private double spawnSeparationFactor = 0.8D;
        private double maxStepSeconds = SECONDS_PER_GAME_TICK;
        private boolean autoSpawn = true;
        private double simulationRadiusBlocks = 4096.0D;
        private double despawnRadiusBlocks = 8192.0D;
        private double offscreenDespawnSeconds = 7200.0D;
        private StormProfile singleCellProfile = StormProfile.SINGLE_CELL;
        private boolean supercellDynamicsEnabled = true;
        private double kinematicsRefreshSeconds = 5.0D;
        private double bunkersDeviationMps = 7.5D;
        private double maxMesocycloneRadiusMeters = 600.0D;
        private int maxSplitGeneration = 1;
        private double splitCooldownSeconds = 120.0D;
        private int maxSplitsPerStorm = 1;
        private double splitSeparationMarginBlocks = 32.0D;

        private Builder() {}

        public Builder secondsPerTick(double value) {
            this.secondsPerTick = value;
            return this;
        }

        public Builder motionScale(double value) {
            this.motionScale = value;
            return this;
        }

        public Builder maxMotionBlocksPerSecond(double value) {
            this.maxMotionBlocksPerSecond = value;
            return this;
        }

        public Builder moistureRelaxationSeconds(double value) {
            this.moistureRelaxationSeconds = value;
            return this;
        }

        public Builder moistureConsumptionFactor(double value) {
            this.moistureConsumptionFactor = value;
            return this;
        }

        public Builder coreFraction(double value) {
            this.coreFraction = value;
            return this;
        }

        public Builder mergeContactFraction(double value) {
            this.mergeContactFraction = value;
            return this;
        }

        public Builder maxStorms(int value) {
            this.maxStorms = value;
            return this;
        }

        public Builder spawnIntervalSeconds(double value) {
            this.spawnIntervalSeconds = value;
            return this;
        }

        public Builder initialSpawnDelaySeconds(double value) {
            this.initialSpawnDelaySeconds = value;
            return this;
        }

        public Builder spawnRadiusBlocks(double value) {
            this.spawnRadiusBlocks = value;
            return this;
        }

        public Builder spawnSeparationFactor(double value) {
            this.spawnSeparationFactor = value;
            return this;
        }

        public Builder maxStepSeconds(double value) {
            this.maxStepSeconds = value;
            return this;
        }

        public Builder autoSpawn(boolean value) {
            this.autoSpawn = value;
            return this;
        }

        public Builder simulationRadiusBlocks(double value) {
            this.simulationRadiusBlocks = value;
            return this;
        }

        public Builder despawnRadiusBlocks(double value) {
            this.despawnRadiusBlocks = value;
            return this;
        }

        public Builder offscreenDespawnSeconds(double value) {
            this.offscreenDespawnSeconds = value;
            return this;
        }

        public Builder singleCellProfile(StormProfile value) {
            this.singleCellProfile = value;
            return this;
        }

        public Builder supercellDynamicsEnabled(boolean value) {
            this.supercellDynamicsEnabled = value;
            return this;
        }

        public Builder kinematicsRefreshSeconds(double value) {
            this.kinematicsRefreshSeconds = value;
            return this;
        }

        public Builder bunkersDeviationMps(double value) {
            this.bunkersDeviationMps = value;
            return this;
        }

        public Builder maxMesocycloneRadiusMeters(double value) {
            this.maxMesocycloneRadiusMeters = value;
            return this;
        }

        public Builder maxSplitGeneration(int value) {
            this.maxSplitGeneration = value;
            return this;
        }

        public Builder splitCooldownSeconds(double value) {
            this.splitCooldownSeconds = value;
            return this;
        }

        public Builder maxSplitsPerStorm(int value) {
            this.maxSplitsPerStorm = value;
            return this;
        }

        public Builder splitSeparationMarginBlocks(double value) {
            this.splitSeparationMarginBlocks = value;
            return this;
        }

        public SimulationConfig build() {
            validatePositive("secondsPerTick", secondsPerTick);
            validatePositive("motionScale", motionScale);
            validatePositive("maxMotionBlocksPerSecond", maxMotionBlocksPerSecond);
            validatePositive("moistureRelaxationSeconds", moistureRelaxationSeconds);
            validateRange("moistureConsumptionFactor", moistureConsumptionFactor, 0.0D, 10.0D);
            validateRange("coreFraction", coreFraction, 0.05D, 0.95D);
            validateRange("mergeContactFraction", mergeContactFraction, 0.05D, 1.0D);
            if (maxStorms < 1) throw new IllegalArgumentException("maxStorms must be at least 1");
            validatePositive("spawnIntervalSeconds", spawnIntervalSeconds);
            if (initialSpawnDelaySeconds < 0.0D) {
                throw new IllegalArgumentException("initialSpawnDelaySeconds must not be negative");
            }
            validatePositive("spawnRadiusBlocks", spawnRadiusBlocks);
            validateRange("spawnSeparationFactor", spawnSeparationFactor, 0.0D, 4.0D);
            validatePositive("maxStepSeconds", maxStepSeconds);
            validatePositive("simulationRadiusBlocks", simulationRadiusBlocks);
            validatePositive("despawnRadiusBlocks", despawnRadiusBlocks);
            if (offscreenDespawnSeconds < 0.0D || !Double.isFinite(offscreenDespawnSeconds)) {
                throw new IllegalArgumentException("offscreenDespawnSeconds must be finite and non-negative");
            }
            if (singleCellProfile == null) throw new IllegalArgumentException("singleCellProfile");
            validateProfile(singleCellProfile);
            validateRange("kinematicsRefreshSeconds", kinematicsRefreshSeconds, 0.05D, 60.0D);
            validateRange("bunkersDeviationMps", bunkersDeviationMps, 0.0D, 15.0D);
            validateRange("maxMesocycloneRadiusMeters", maxMesocycloneRadiusMeters, 80.0D, 1500.0D);
            validateIntRange("maxSplitGeneration", maxSplitGeneration, 0, 4);
            validateRange("splitCooldownSeconds", splitCooldownSeconds, 0.0D, 3600.0D);
            validateIntRange("maxSplitsPerStorm", maxSplitsPerStorm, 0, 4);
            validateRange("splitSeparationMarginBlocks", splitSeparationMarginBlocks, 8.0D, 256.0D);
            return new SimulationConfig(this);
        }

        private static void validateIntRange(String name, int value, int min, int max) {
            if (value < min || value > max) {
                throw new IllegalArgumentException(name + " must be between " + min + " and " + max);
            }
        }

        private static void validatePositive(String name, double value) {
            if (!(value > 0.0D) || Double.isInfinite(value) || Double.isNaN(value)) {
                throw new IllegalArgumentException(name + " must be finite and positive");
            }
        }

        private static void validateProfile(StormProfile profile) {
            validatePositive("profile.minLifetimeSeconds", profile.minLifetimeSeconds());
            validatePositive("profile.maxLifetimeSeconds", profile.maxLifetimeSeconds());
            if (profile.maxLifetimeSeconds() < profile.minLifetimeSeconds()) {
                throw new IllegalArgumentException("profile lifetime range is inverted");
            }
            validateRange("profile.formingEndFraction", profile.formingEndFraction(), 0.01D, 0.98D);
            validateRange("profile.matureEndFraction", profile.matureEndFraction(), 0.02D, 0.99D);
            if (profile.matureEndFraction() <= profile.formingEndFraction()) {
                throw new IllegalArgumentException("profile mature end must be after forming end");
            }
            validatePositive("profile.minRadiusMeters", profile.minRadiusMeters());
            validatePositive("profile.maxRadiusMeters", profile.maxRadiusMeters());
            if (profile.maxRadiusMeters() < profile.minRadiusMeters()) {
                throw new IllegalArgumentException("profile radius range is inverted");
            }
            validateRange("profile.minPeakIntensity", profile.minPeakIntensity(), 0.0D, 1.0D);
            validateRange("profile.maxPeakIntensity", profile.maxPeakIntensity(), 0.0D, 1.0D);
            if (profile.maxPeakIntensity() < profile.minPeakIntensity()) {
                throw new IllegalArgumentException("profile intensity range is inverted");
            }
        }

        private static void validateRange(String name, double value, double min, double max) {
            if (!Double.isFinite(value) || value < min || value > max) {
                throw new IllegalArgumentException(name + " must be finite and between " + min + " and " + max);
            }
        }
    }
}
