package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/** One deterministic flash request emitted by a storm's electrification timer. */
public final class LightningFlashRequest {

    public final long stormId;
    public final long sequence;
    public final double charge01;
    public final double power01;
    public final double flashRatePerSecond;

    public LightningFlashRequest(long stormId, long sequence, double charge01, double power01,
        double flashRatePerSecond) {
        this.stormId = stormId;
        this.sequence = Math.max(0L, sequence);
        this.charge01 = clamp01(charge01);
        this.power01 = clamp01(power01);
        this.flashRatePerSecond = Math.max(0.0D, Double.isFinite(flashRatePerSecond) ? flashRatePerSecond : 0.0D);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }
}
