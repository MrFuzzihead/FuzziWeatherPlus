package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/** Coarse severity bucket for observed hazards and warnings. */
public enum HazardSeverity {

    NONE,
    MINOR,
    MODERATE,
    SEVERE,
    EXTREME;

    public boolean isAtLeast(HazardSeverity other) {
        return other == null || ordinal() >= other.ordinal();
    }

    public static HazardSeverity fromOrdinal(int ordinal) {
        HazardSeverity[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return NONE;
        return values[ordinal];
    }
}
