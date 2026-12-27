package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;

/**
 * Pure deterministic storm-electrification model. Charge separation is driven by a mature storm's updraft proxy,
 * ice/graupel proxy (bulk hail or optional grid graupel) and instability, then decays when those inputs fade.
 * Hysteresis starts lightning once charge crosses the onset threshold and keeps the storm electrified until charge
 * falls below the shutdown threshold or the storm leaves the mature stage.
 */
public final class LightningModel {

    private LightningModel() {}

    public static ElectrificationState update(ElectrificationState current, Input input, LightningConfig config,
        double dtSeconds) {
        ElectrificationState state = current == null ? ElectrificationState.initial() : current;
        LightningConfig safeConfig = config == null ? LightningConfig.defaults() : config;
        if (input == null || !(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) return state;

        if (!safeConfig.enabled || !input.active) return inactivePreservingSequence(state);

        double intensity = clamp01(input.intensity01);
        double moisture = clamp01(input.moisture01);
        double instability = clamp01(input.instability01);
        double iceProxy = clamp01(Math.max(input.hailIntensity01, input.graupelProxy01));
        double coldPool = clamp01(input.coldPool01);
        double updraft = clamp01((intensity - 0.20D) / 0.75D);
        boolean capable = input.stage == LifecycleStage.MATURE && intensity >= safeConfig.minIntensity01
            && moisture >= safeConfig.minMoisture01;
        double weighted = clamp01(
            safeConfig.updraftWeight + safeConfig.iceWeight * iceProxy + safeConfig.instabilityWeight * instability);
        double production = clamp01(updraft * weighted * (0.55D + 0.45D * moisture) * (1.0D - 0.20D * coldPool));

        double charge = state.charge01;
        if (capable) {
            charge = clamp01(charge + production * safeConfig.chargeBuildRate * dtSeconds);
        } else {
            double decayScale = input.stage == LifecycleStage.DISSIPATING ? 2.0D : 1.0D;
            charge = clamp01(charge - safeConfig.chargeDecayRate * decayScale * dtSeconds);
        }

        boolean electrified = state.electrified;
        if (!electrified) {
            if (capable && charge >= safeConfig.onsetCharge01) electrified = true;
        } else if (input.stage != LifecycleStage.MATURE || charge < safeConfig.shutdownCharge01) {
            electrified = false;
        }

        double positive = clamp01(charge * (0.55D + 0.35D * updraft));
        double negative = clamp01(charge * (0.55D + 0.35D * iceProxy));
        double separation = clamp01(charge * (0.45D + 0.35D * updraft + 0.20D * iceProxy));

        double timer = 0.0D;
        double rate = 0.0D;
        long sequence = state.flashSequence;
        long pending = state.pendingFlashSequence;
        if (electrified) {
            double vigor = clamp01(
                charge * (0.35D + 0.35D * updraft + 0.30D * iceProxy) * (0.65D + 0.35D * instability));
            double interval = safeConfig.maxFlashIntervalSeconds
                - (safeConfig.maxFlashIntervalSeconds - safeConfig.minFlashIntervalSeconds) * vigor;
            interval = Math.max(safeConfig.minFlashIntervalSeconds, interval);
            rate = 1.0D / interval;
            if (!state.electrified) {
                timer = safeConfig.maxFlashIntervalSeconds * 0.5D;
            } else {
                timer = state.flashTimerSeconds > 0.0D ? state.flashTimerSeconds : interval;
            }
            timer -= dtSeconds;
            if (timer <= 0.0D) {
                if (pending == 0L) {
                    sequence++;
                    pending = sequence;
                }
                timer = interval;
            }
        } else {
            pending = 0L;
        }

        return new ElectrificationState(
            charge,
            positive,
            negative,
            separation,
            production,
            timer,
            rate,
            electrified,
            sequence,
            pending);
    }

    private static ElectrificationState inactivePreservingSequence(ElectrificationState state) {
        return new ElectrificationState(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, false, state.flashSequence, 0L);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }

    /** Sanitized inputs for one electrification update. */
    public static final class Input {

        public final boolean active;
        public final LifecycleStage stage;
        public final double intensity01;
        public final double moisture01;
        public final double instability01;
        public final double hailIntensity01;
        public final double graupelProxy01;
        public final double coldPool01;

        public Input(boolean active, LifecycleStage stage, double intensity01, double moisture01, double instability01,
            double hailIntensity01, double graupelProxy01, double coldPool01) {
            this.active = active;
            this.stage = stage == null ? LifecycleStage.FORMING : stage;
            this.intensity01 = clamp01(intensity01);
            this.moisture01 = clamp01(moisture01);
            this.instability01 = clamp01(instability01);
            this.hailIntensity01 = clamp01(hailIntensity01);
            this.graupelProxy01 = clamp01(graupelProxy01);
            this.coldPool01 = clamp01(coldPool01);
        }
    }
}
