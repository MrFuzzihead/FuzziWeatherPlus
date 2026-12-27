package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Opt-in bounded tuning for M6.3c storm morphology/subtype, anvil/outflow/cold-pool coupling and cyclic
 * tornadogenesis/funnel proxies. Disabled by default so legacy/M6.3b outputs remain unchanged. All values are finite
 * and clamped; this is a deterministic proxy layer, not a cloud-resolving, vortex or damage model.
 */
public final class StormFidelityConfig {

    public final boolean enabled;
    public final double lpMoistureMax01;
    public final double hpMoistureMin01;
    public final double anvilGain;
    public final double outflowGain;
    public final double coldPoolUpdraftCouplingGain;
    public final double mcsBowOrganizationGain;
    public final double hailSizeGain;
    public final double maxHailDiameterMm;
    public final double lpPrecipitationEfficiencyFactor;
    public final double hpPrecipitationEfficiencyFactor;
    public final double classicPrecipitationEfficiencyFactor;
    public final boolean cyclicTornadogenesisEnabled;
    public final int maxCyclesPerSupercell;
    public final double cyclicCooldownScale;
    public final double lpTornadoForcingScale;
    public final double hpTornadoForcingScale;
    public final int tornadoFunnelSegments;
    public final double vortexTiltGain;
    public final double debrisCloudGain;

    private StormFidelityConfig(Builder b) {
        this.enabled = b.enabled;
        this.lpMoistureMax01 = clamp(finite(b.lpMoistureMax01, 0.55D), 0.25D, 0.75D);
        double hp = clamp(finite(b.hpMoistureMin01, 0.78D), 0.5D, 0.95D);
        if (hp < this.lpMoistureMax01 + 0.05D) hp = this.lpMoistureMax01 + 0.05D;
        this.hpMoistureMin01 = Math.min(0.95D, hp);
        this.anvilGain = clamp(finite(b.anvilGain, 0.5D), 0.0D, 2.0D);
        this.outflowGain = clamp(finite(b.outflowGain, 0.5D), 0.0D, 2.0D);
        this.coldPoolUpdraftCouplingGain = clamp(finite(b.coldPoolUpdraftCouplingGain, 0.3D), 0.0D, 1.5D);
        this.mcsBowOrganizationGain = clamp(finite(b.mcsBowOrganizationGain, 0.3D), 0.0D, 1.5D);
        this.hailSizeGain = clamp(finite(b.hailSizeGain, 1.0D), 0.0D, 3.0D);
        this.maxHailDiameterMm = clamp(finite(b.maxHailDiameterMm, 80.0D), 5.0D, 200.0D);
        this.lpPrecipitationEfficiencyFactor = clamp(finite(b.lpPrecipitationEfficiencyFactor, 0.65D), 0.1D, 2.0D);
        this.hpPrecipitationEfficiencyFactor = clamp(finite(b.hpPrecipitationEfficiencyFactor, 1.30D), 0.1D, 2.0D);
        this.classicPrecipitationEfficiencyFactor = clamp(
            finite(b.classicPrecipitationEfficiencyFactor, 1.0D),
            0.1D,
            2.0D);
        this.cyclicTornadogenesisEnabled = b.cyclicTornadogenesisEnabled;
        this.maxCyclesPerSupercell = clampInt(b.maxCyclesPerSupercell, 1, 8);
        this.cyclicCooldownScale = clamp(finite(b.cyclicCooldownScale, 0.5D), 0.0D, 1.0D);
        this.lpTornadoForcingScale = clamp(finite(b.lpTornadoForcingScale, 0.85D), 0.0D, 2.0D);
        this.hpTornadoForcingScale = clamp(finite(b.hpTornadoForcingScale, 1.15D), 0.0D, 2.0D);
        this.tornadoFunnelSegments = clampInt(b.tornadoFunnelSegments, 3, 9);
        this.vortexTiltGain = clamp(finite(b.vortexTiltGain, 1.0D), 0.0D, 2.0D);
        this.debrisCloudGain = clamp(finite(b.debrisCloudGain, 0.5D), 0.0D, 2.0D);
    }

    public static StormFidelityConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    public static final class Builder {

        private boolean enabled;
        private double lpMoistureMax01 = 0.55D;
        private double hpMoistureMin01 = 0.78D;
        private double anvilGain = 0.5D;
        private double outflowGain = 0.5D;
        private double coldPoolUpdraftCouplingGain = 0.3D;
        private double mcsBowOrganizationGain = 0.3D;
        private double hailSizeGain = 1.0D;
        private double maxHailDiameterMm = 80.0D;
        private double lpPrecipitationEfficiencyFactor = 0.65D;
        private double hpPrecipitationEfficiencyFactor = 1.30D;
        private double classicPrecipitationEfficiencyFactor = 1.0D;
        private boolean cyclicTornadogenesisEnabled = true;
        private int maxCyclesPerSupercell = 4;
        private double cyclicCooldownScale = 0.5D;
        private double lpTornadoForcingScale = 0.85D;
        private double hpTornadoForcingScale = 1.15D;
        private int tornadoFunnelSegments = 5;
        private double vortexTiltGain = 1.0D;
        private double debrisCloudGain = 0.5D;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder lpMoistureMax01(double v) {
            this.lpMoistureMax01 = v;
            return this;
        }

        public Builder hpMoistureMin01(double v) {
            this.hpMoistureMin01 = v;
            return this;
        }

        public Builder anvilGain(double v) {
            this.anvilGain = v;
            return this;
        }

        public Builder outflowGain(double v) {
            this.outflowGain = v;
            return this;
        }

        public Builder coldPoolUpdraftCouplingGain(double v) {
            this.coldPoolUpdraftCouplingGain = v;
            return this;
        }

        public Builder mcsBowOrganizationGain(double v) {
            this.mcsBowOrganizationGain = v;
            return this;
        }

        public Builder hailSizeGain(double v) {
            this.hailSizeGain = v;
            return this;
        }

        public Builder maxHailDiameterMm(double v) {
            this.maxHailDiameterMm = v;
            return this;
        }

        public Builder lpPrecipitationEfficiencyFactor(double v) {
            this.lpPrecipitationEfficiencyFactor = v;
            return this;
        }

        public Builder hpPrecipitationEfficiencyFactor(double v) {
            this.hpPrecipitationEfficiencyFactor = v;
            return this;
        }

        public Builder classicPrecipitationEfficiencyFactor(double v) {
            this.classicPrecipitationEfficiencyFactor = v;
            return this;
        }

        public Builder cyclicTornadogenesisEnabled(boolean v) {
            this.cyclicTornadogenesisEnabled = v;
            return this;
        }

        public Builder maxCyclesPerSupercell(int v) {
            this.maxCyclesPerSupercell = v;
            return this;
        }

        public Builder cyclicCooldownScale(double v) {
            this.cyclicCooldownScale = v;
            return this;
        }

        public Builder lpTornadoForcingScale(double v) {
            this.lpTornadoForcingScale = v;
            return this;
        }

        public Builder hpTornadoForcingScale(double v) {
            this.hpTornadoForcingScale = v;
            return this;
        }

        public Builder tornadoFunnelSegments(int v) {
            this.tornadoFunnelSegments = v;
            return this;
        }

        public Builder vortexTiltGain(double v) {
            this.vortexTiltGain = v;
            return this;
        }

        public Builder debrisCloudGain(double v) {
            this.debrisCloudGain = v;
            return this;
        }

        public StormFidelityConfig build() {
            return new StormFidelityConfig(this);
        }
    }
}
