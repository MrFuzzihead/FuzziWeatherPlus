package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/**
 * Immutable bounded storm-electrification snapshot. Charge, dipole separation, flash cadence and sequence counters
 * are deterministic and persisted with storm snapshots.
 */
public final class ElectrificationState {

    public final double charge01;
    public final double positiveCharge01;
    public final double negativeCharge01;
    public final double separation01;
    public final double lastProduction01;
    public final double flashTimerSeconds;
    public final double flashRatePerSecond;
    public final boolean electrified;
    public final long flashSequence;
    public final long pendingFlashSequence;

    public ElectrificationState(double charge01, double positiveCharge01, double negativeCharge01, double separation01,
        double lastProduction01, double flashTimerSeconds, double flashRatePerSecond, boolean electrified,
        long flashSequence, long pendingFlashSequence) {
        this.charge01 = clamp01(charge01);
        this.positiveCharge01 = clamp01(positiveCharge01);
        this.negativeCharge01 = clamp01(negativeCharge01);
        this.separation01 = clamp01(separation01);
        this.lastProduction01 = clamp01(lastProduction01);
        this.flashTimerSeconds = Math.max(0.0D, finiteOrZero(flashTimerSeconds));
        this.flashRatePerSecond = Math.max(0.0D, finiteOrZero(flashRatePerSecond));
        this.electrified = electrified;
        this.flashSequence = Math.max(0L, flashSequence);
        this.pendingFlashSequence = Math.max(0L, Math.min(pendingFlashSequence, this.flashSequence));
    }

    public static ElectrificationState initial() {
        return new ElectrificationState(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, false, 0L, 0L);
    }

    public static ElectrificationState inactive() {
        return initial();
    }

    public boolean hasPendingFlash() {
        return pendingFlashSequence > 0L;
    }

    public ElectrificationState withPendingCleared() {
        if (pendingFlashSequence == 0L) return this;
        return new ElectrificationState(
            charge01,
            positiveCharge01,
            negativeCharge01,
            separation01,
            lastProduction01,
            flashTimerSeconds,
            flashRatePerSecond,
            electrified,
            flashSequence,
            0L);
    }

    /** Combines two electrified storms during a merge, keeping the stronger charge and sequence counters. */
    public static ElectrificationState merge(ElectrificationState first, ElectrificationState second) {
        if (first == null) return second == null ? initial() : second;
        if (second == null) return first;
        return new ElectrificationState(
            Math.max(first.charge01, second.charge01),
            Math.max(first.positiveCharge01, second.positiveCharge01),
            Math.max(first.negativeCharge01, second.negativeCharge01),
            Math.max(first.separation01, second.separation01),
            Math.max(first.lastProduction01, second.lastProduction01),
            Math.min(first.flashTimerSeconds, second.flashTimerSeconds),
            Math.max(first.flashRatePerSecond, second.flashRatePerSecond),
            first.electrified || second.electrified,
            Math.max(first.flashSequence, second.flashSequence),
            Math.max(first.pendingFlashSequence, second.pendingFlashSequence));
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }
}
