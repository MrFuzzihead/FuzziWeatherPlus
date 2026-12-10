package com.mrfuzzihead.fuzziweatherplus.climate;

/** Selects whether the advanced climate anomalies participate in point sampling. */
public enum ClimateMode {
    /** Baseline biome/elevation + diurnal/season only; the original Phase 1 behavior. */
    SIMPLE,
    /** Baseline plus fronts, air masses, pressure systems, moving moisture and instability. */
    SIMULATION
}
