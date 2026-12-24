package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Immutable exposure tuning values with validated defaults. */
public final class ExposureConfig {

    public static final String DEFAULT_GLASS_BLOCK_NAMES = "minecraft:glass, minecraft:stained_glass, minecraft:glass_pane, minecraft:stained_glass_pane";
    public static final String DEFAULT_HEAT_BLOCK_NAMES = "minecraft:fire, minecraft:lava, minecraft:flowing_lava, minecraft:lit_furnace";

    private final boolean enabled;
    private final boolean effectsEnabled;
    private final boolean hudEnabled;
    private final boolean detailedHud;
    private final int sampleIntervalTicks;
    private final int syncIntervalTicks;
    private final int shelterScanHeight;
    private final int heatRadiusBlocks;
    private final int maxSamplingScansPerTick;
    private final double chillEffectThreshold;
    private final double movementPenaltyMax;
    private final double miningPenaltyMax;
    private final String glassBlockNames;
    private final String heatBlockNames;
    private final boolean snowAccumulationEnabled;
    private final boolean snowMeltEnabled;
    private final int snowTickIntervalTicks;
    private final int snowMaxOpsPerTick;
    private final int snowMeltMaxOpsPerTick;
    private final int snowRadiusBlocks;
    private final double snowMinIntensity;
    private final double snowMaxTemperatureCelsius;
    private final double snowMeltMinTemperatureCelsius;
    private final int snowAttemptsPerOperation;

    private ExposureConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.effectsEnabled = builder.effectsEnabled;
        this.hudEnabled = builder.hudEnabled;
        this.detailedHud = builder.detailedHud;
        this.sampleIntervalTicks = clampInt(builder.sampleIntervalTicks, 1, 1200, 10);
        this.syncIntervalTicks = clampInt(builder.syncIntervalTicks, 1, 1200, 10);
        this.shelterScanHeight = clampInt(builder.shelterScanHeight, 0, 256, 24);
        this.heatRadiusBlocks = clampInt(builder.heatRadiusBlocks, 0, 32, 4);
        this.maxSamplingScansPerTick = clampInt(builder.maxSamplingScansPerTick, 0, 256, 8);
        this.chillEffectThreshold = clamp01(builder.chillEffectThreshold, 0.35D);
        this.movementPenaltyMax = clamp01(builder.movementPenaltyMax, 0.10D);
        this.miningPenaltyMax = clamp01(builder.miningPenaltyMax, 0.08D);
        this.glassBlockNames = builder.glassBlockNames == null ? DEFAULT_GLASS_BLOCK_NAMES : builder.glassBlockNames;
        this.heatBlockNames = builder.heatBlockNames == null ? DEFAULT_HEAT_BLOCK_NAMES : builder.heatBlockNames;
        this.snowAccumulationEnabled = builder.snowAccumulationEnabled;
        this.snowMeltEnabled = builder.snowMeltEnabled;
        this.snowTickIntervalTicks = clampInt(builder.snowTickIntervalTicks, 1, 1200, 5);
        this.snowMaxOpsPerTick = clampInt(builder.snowMaxOpsPerTick, 0, 64, 2);
        this.snowMeltMaxOpsPerTick = clampInt(builder.snowMeltMaxOpsPerTick, 0, 64, 2);
        this.snowRadiusBlocks = clampInt(builder.snowRadiusBlocks, 0, 128, 32);
        this.snowMinIntensity = clamp01(builder.snowMinIntensity, 0.35D);
        this.snowMaxTemperatureCelsius = finite(builder.snowMaxTemperatureCelsius, 0.5D);
        this.snowMeltMinTemperatureCelsius = finite(builder.snowMeltMinTemperatureCelsius, 1.0D);
        this.snowAttemptsPerOperation = clampInt(builder.snowAttemptsPerOperation, 1, 64, 4);
    }

    public static ExposureConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean getEnabled() {
        return enabled;
    }

    public boolean isEffectsEnabled() {
        return effectsEnabled;
    }

    public boolean getEffectsEnabled() {
        return effectsEnabled;
    }

    public boolean isHudEnabled() {
        return hudEnabled;
    }

    public boolean getHudEnabled() {
        return hudEnabled;
    }

    public boolean isDetailedHud() {
        return detailedHud;
    }

    public boolean getDetailedHud() {
        return detailedHud;
    }

    public int getSampleIntervalTicks() {
        return sampleIntervalTicks;
    }

    public int getSyncIntervalTicks() {
        return syncIntervalTicks;
    }

    public int getShelterScanHeight() {
        return shelterScanHeight;
    }

    public int getHeatRadiusBlocks() {
        return heatRadiusBlocks;
    }

    public int getMaxSamplingScansPerTick() {
        return maxSamplingScansPerTick;
    }

    public double getChillEffectThreshold() {
        return chillEffectThreshold;
    }

    public double getMovementPenaltyMax() {
        return movementPenaltyMax;
    }

    public double getMiningPenaltyMax() {
        return miningPenaltyMax;
    }

    public String getGlassBlockNames() {
        return glassBlockNames;
    }

    public String getHeatBlockNames() {
        return heatBlockNames;
    }

    public boolean isSnowAccumulationEnabled() {
        return snowAccumulationEnabled;
    }

    public boolean getSnowAccumulationEnabled() {
        return snowAccumulationEnabled;
    }

    public boolean isSnowMeltEnabled() {
        return snowMeltEnabled;
    }

    public boolean getSnowMeltEnabled() {
        return snowMeltEnabled;
    }

    public int getSnowTickIntervalTicks() {
        return snowTickIntervalTicks;
    }

    public int getSnowMaxOpsPerTick() {
        return snowMaxOpsPerTick;
    }

    public int getSnowMeltMaxOpsPerTick() {
        return snowMeltMaxOpsPerTick;
    }

    public int getSnowRadiusBlocks() {
        return snowRadiusBlocks;
    }

    public double getSnowMinIntensity() {
        return snowMinIntensity;
    }

    public double getSnowMaxTemperatureCelsius() {
        return snowMaxTemperatureCelsius;
    }

    public double getSnowMeltMinTemperatureCelsius() {
        return snowMeltMinTemperatureCelsius;
    }

    public int getSnowAttemptsPerOperation() {
        return snowAttemptsPerOperation;
    }

    public static final class Builder {

        public boolean enabled = true;
        public boolean effectsEnabled = true;
        public boolean hudEnabled = true;
        public boolean detailedHud = false;
        public int sampleIntervalTicks = 10;
        public int syncIntervalTicks = 10;
        public int shelterScanHeight = 24;
        public int heatRadiusBlocks = 4;
        public int maxSamplingScansPerTick = 8;
        public double chillEffectThreshold = 0.35D;
        public double movementPenaltyMax = 0.10D;
        public double miningPenaltyMax = 0.08D;
        public String glassBlockNames = DEFAULT_GLASS_BLOCK_NAMES;
        public String heatBlockNames = DEFAULT_HEAT_BLOCK_NAMES;
        public boolean snowAccumulationEnabled = false;
        public boolean snowMeltEnabled = true;
        public int snowTickIntervalTicks = 5;
        public int snowMaxOpsPerTick = 2;
        public int snowMeltMaxOpsPerTick = 2;
        public int snowRadiusBlocks = 32;
        public double snowMinIntensity = 0.35D;
        public double snowMaxTemperatureCelsius = 0.5D;
        public double snowMeltMinTemperatureCelsius = 1.0D;
        public int snowAttemptsPerOperation = 4;

        private Builder() {}

        public Builder withEnabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder withEffectsEnabled(boolean value) {
            this.effectsEnabled = value;
            return this;
        }

        public Builder withHudEnabled(boolean value) {
            this.hudEnabled = value;
            return this;
        }

        public Builder withDetailedHud(boolean value) {
            this.detailedHud = value;
            return this;
        }

        public Builder withSampleIntervalTicks(int value) {
            this.sampleIntervalTicks = value;
            return this;
        }

        public Builder withSyncIntervalTicks(int value) {
            this.syncIntervalTicks = value;
            return this;
        }

        public Builder withShelterScanHeight(int value) {
            this.shelterScanHeight = value;
            return this;
        }

        public Builder withHeatRadiusBlocks(int value) {
            this.heatRadiusBlocks = value;
            return this;
        }

        public Builder withMaxSamplingScansPerTick(int value) {
            this.maxSamplingScansPerTick = value;
            return this;
        }

        public Builder withChillEffectThreshold(double value) {
            this.chillEffectThreshold = value;
            return this;
        }

        public Builder withMovementPenaltyMax(double value) {
            this.movementPenaltyMax = value;
            return this;
        }

        public Builder withMiningPenaltyMax(double value) {
            this.miningPenaltyMax = value;
            return this;
        }

        public Builder withGlassBlockNames(String value) {
            this.glassBlockNames = value;
            return this;
        }

        public Builder withHeatBlockNames(String value) {
            this.heatBlockNames = value;
            return this;
        }

        public Builder withSnowAccumulationEnabled(boolean value) {
            this.snowAccumulationEnabled = value;
            return this;
        }

        public Builder withSnowMeltEnabled(boolean value) {
            this.snowMeltEnabled = value;
            return this;
        }

        public Builder withSnowTickIntervalTicks(int value) {
            this.snowTickIntervalTicks = value;
            return this;
        }

        public Builder withSnowMaxOpsPerTick(int value) {
            this.snowMaxOpsPerTick = value;
            return this;
        }

        public Builder withSnowMeltMaxOpsPerTick(int value) {
            this.snowMeltMaxOpsPerTick = value;
            return this;
        }

        public Builder withSnowRadiusBlocks(int value) {
            this.snowRadiusBlocks = value;
            return this;
        }

        public Builder withSnowMinIntensity(double value) {
            this.snowMinIntensity = value;
            return this;
        }

        public Builder withSnowMaxTemperatureCelsius(double value) {
            this.snowMaxTemperatureCelsius = value;
            return this;
        }

        public Builder withSnowMeltMinTemperatureCelsius(double value) {
            this.snowMeltMinTemperatureCelsius = value;
            return this;
        }

        public Builder withSnowAttemptsPerOperation(int value) {
            this.snowAttemptsPerOperation = value;
            return this;
        }

        public ExposureConfig build() {
            return new ExposureConfig(this);
        }
    }

    private static int clampInt(int value, int min, int max, int fallback) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static double clamp01(double value, double fallback) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return fallback;
        }
        if (value < 0.0D) {
            return 0.0D;
        }
        if (value > 1.0D) {
            return 1.0D;
        }
        return value;
    }

    private static double finite(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }
}
