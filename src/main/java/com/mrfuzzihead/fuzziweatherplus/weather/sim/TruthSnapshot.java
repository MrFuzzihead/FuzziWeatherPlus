package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Result of projecting a local field onto the global weather contract. */
public final class TruthSnapshot {

    public final boolean raining;
    public final boolean thundering;
    public final double rainStrength;
    public final double thunderStrength;
    public final long dominantStormId;

    public TruthSnapshot(boolean raining, boolean thundering, double rainStrength, double thunderStrength,
        long dominantStormId) {
        this.raining = raining;
        this.thundering = thundering;
        this.rainStrength = rainStrength;
        this.thunderStrength = thunderStrength;
        this.dominantStormId = dominantStormId;
    }
}
