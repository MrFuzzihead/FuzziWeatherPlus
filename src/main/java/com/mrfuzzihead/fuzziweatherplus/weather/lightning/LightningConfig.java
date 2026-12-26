package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/** Immutable bounded tuning for storm electrification, flash cadence and strike geometry. */
public final class LightningConfig {

    public final boolean enabled;
    public final double chargeBuildRate;
    public final double chargeDecayRate;
    public final double onsetCharge01;
    public final double shutdownCharge01;
    public final double minIntensity01;
    public final double minMoisture01;
    public final double updraftWeight;
    public final double iceWeight;
    public final double instabilityWeight;
    public final double icChance;
    public final double ccChance;
    public final double cgChance;
    public final double minFlashIntervalSeconds;
    public final double maxFlashIntervalSeconds;
    public final double groundStrikeRadiusFraction;
    public final double cloudStrikeSpreadFactor;
    public final int leaderSegments;
    public final int maxBranches;
    public final double branchLengthFraction;
    public final int maxResidentStrikes;

    private LightningConfig(Builder builder) {
        this.enabled = builder.enabled;
        this.chargeBuildRate = clamp(finiteOrDefault(builder.chargeBuildRate, 0.12D), 0.0D, 2.0D);
        this.chargeDecayRate = clamp(finiteOrDefault(builder.chargeDecayRate, 0.08D), 0.0D, 2.0D);
        this.onsetCharge01 = clamp(finiteOrDefault(builder.onsetCharge01, 0.30D), 0.05D, 0.95D);
        this.shutdownCharge01 = clamp(
            finiteOrDefault(builder.shutdownCharge01, 0.15D),
            0.0D,
            Math.max(0.0D, this.onsetCharge01 - 0.01D));
        this.minIntensity01 = clamp(finiteOrDefault(builder.minIntensity01, 0.35D), 0.0D, 1.0D);
        this.minMoisture01 = clamp(finiteOrDefault(builder.minMoisture01, 0.20D), 0.0D, 1.0D);
        this.updraftWeight = clamp(finiteOrDefault(builder.updraftWeight, 0.45D), 0.0D, 1.0D);
        this.iceWeight = clamp(finiteOrDefault(builder.iceWeight, 0.35D), 0.0D, 1.0D);
        this.instabilityWeight = clamp(finiteOrDefault(builder.instabilityWeight, 0.20D), 0.0D, 1.0D);
        this.icChance = clamp(finiteOrDefault(builder.icChance, 0.65D), 0.0D, 1.0D);
        this.ccChance = clamp(finiteOrDefault(builder.ccChance, 0.20D), 0.0D, 1.0D);
        this.cgChance = clamp(finiteOrDefault(builder.cgChance, 0.15D), 0.0D, 1.0D);
        double minInterval = clamp(finiteOrDefault(builder.minFlashIntervalSeconds, 1.5D), 0.25D, 60.0D);
        double maxInterval = clamp(finiteOrDefault(builder.maxFlashIntervalSeconds, 8.0D), minInterval, 120.0D);
        this.minFlashIntervalSeconds = minInterval;
        this.maxFlashIntervalSeconds = maxInterval;
        this.groundStrikeRadiusFraction = clamp(
            finiteOrDefault(builder.groundStrikeRadiusFraction, 0.85D),
            0.05D,
            1.0D);
        this.cloudStrikeSpreadFactor = clamp(finiteOrDefault(builder.cloudStrikeSpreadFactor, 0.65D), 0.05D, 1.5D);
        this.leaderSegments = clampInt(builder.leaderSegments, 3, 32);
        this.maxBranches = clampInt(builder.maxBranches, 0, 12);
        this.branchLengthFraction = clamp(finiteOrDefault(builder.branchLengthFraction, 0.35D), 0.05D, 1.0D);
        this.maxResidentStrikes = clampInt(builder.maxResidentStrikes, 8, 256);
    }

    public static LightningConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public double totalTypeChance() {
        return icChance + ccChance + cgChance;
    }

    public double icShare() {
        double total = totalTypeChance();
        return total > 0.0D ? icChance / total : 0.0D;
    }

    public double ccShare() {
        double total = totalTypeChance();
        return total > 0.0D ? ccChance / total : 0.0D;
    }

    public double cgShare() {
        double total = totalTypeChance();
        return total > 0.0D ? cgChance / total : 1.0D;
    }

    public Builder toBuilder() {
        return new Builder().enabled(enabled)
            .chargeBuildRate(chargeBuildRate)
            .chargeDecayRate(chargeDecayRate)
            .onsetCharge01(onsetCharge01)
            .shutdownCharge01(shutdownCharge01)
            .minIntensity01(minIntensity01)
            .minMoisture01(minMoisture01)
            .updraftWeight(updraftWeight)
            .iceWeight(iceWeight)
            .instabilityWeight(instabilityWeight)
            .icChance(icChance)
            .ccChance(ccChance)
            .cgChance(cgChance)
            .minFlashIntervalSeconds(minFlashIntervalSeconds)
            .maxFlashIntervalSeconds(maxFlashIntervalSeconds)
            .groundStrikeRadiusFraction(groundStrikeRadiusFraction)
            .cloudStrikeSpreadFactor(cloudStrikeSpreadFactor)
            .leaderSegments(leaderSegments)
            .maxBranches(maxBranches)
            .branchLengthFraction(branchLengthFraction)
            .maxResidentStrikes(maxResidentStrikes);
    }

    public static final class Builder {

        private boolean enabled = true;
        private double chargeBuildRate = 0.12D;
        private double chargeDecayRate = 0.08D;
        private double onsetCharge01 = 0.30D;
        private double shutdownCharge01 = 0.15D;
        private double minIntensity01 = 0.35D;
        private double minMoisture01 = 0.20D;
        private double updraftWeight = 0.45D;
        private double iceWeight = 0.35D;
        private double instabilityWeight = 0.20D;
        private double icChance = 0.65D;
        private double ccChance = 0.20D;
        private double cgChance = 0.15D;
        private double minFlashIntervalSeconds = 1.5D;
        private double maxFlashIntervalSeconds = 8.0D;
        private double groundStrikeRadiusFraction = 0.85D;
        private double cloudStrikeSpreadFactor = 0.65D;
        private int leaderSegments = 8;
        private int maxBranches = 4;
        private double branchLengthFraction = 0.35D;
        private int maxResidentStrikes = 64;

        public Builder enabled(boolean value) {
            this.enabled = value;
            return this;
        }

        public Builder chargeBuildRate(double value) {
            this.chargeBuildRate = value;
            return this;
        }

        public Builder chargeDecayRate(double value) {
            this.chargeDecayRate = value;
            return this;
        }

        public Builder onsetCharge01(double value) {
            this.onsetCharge01 = value;
            return this;
        }

        public Builder shutdownCharge01(double value) {
            this.shutdownCharge01 = value;
            return this;
        }

        public Builder minIntensity01(double value) {
            this.minIntensity01 = value;
            return this;
        }

        public Builder minMoisture01(double value) {
            this.minMoisture01 = value;
            return this;
        }

        public Builder updraftWeight(double value) {
            this.updraftWeight = value;
            return this;
        }

        public Builder iceWeight(double value) {
            this.iceWeight = value;
            return this;
        }

        public Builder instabilityWeight(double value) {
            this.instabilityWeight = value;
            return this;
        }

        public Builder icChance(double value) {
            this.icChance = value;
            return this;
        }

        public Builder ccChance(double value) {
            this.ccChance = value;
            return this;
        }

        public Builder cgChance(double value) {
            this.cgChance = value;
            return this;
        }

        public Builder minFlashIntervalSeconds(double value) {
            this.minFlashIntervalSeconds = value;
            return this;
        }

        public Builder maxFlashIntervalSeconds(double value) {
            this.maxFlashIntervalSeconds = value;
            return this;
        }

        public Builder groundStrikeRadiusFraction(double value) {
            this.groundStrikeRadiusFraction = value;
            return this;
        }

        public Builder cloudStrikeSpreadFactor(double value) {
            this.cloudStrikeSpreadFactor = value;
            return this;
        }

        public Builder leaderSegments(int value) {
            this.leaderSegments = value;
            return this;
        }

        public Builder maxBranches(int value) {
            this.maxBranches = value;
            return this;
        }

        public Builder branchLengthFraction(double value) {
            this.branchLengthFraction = value;
            return this;
        }

        public Builder maxResidentStrikes(int value) {
            this.maxResidentStrikes = value;
            return this;
        }

        public LightningConfig build() {
            return new LightningConfig(this);
        }
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clamp(double value, double min, double max) {
        if (!(value > min)) return min;
        if (value > max) return max;
        return value;
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
