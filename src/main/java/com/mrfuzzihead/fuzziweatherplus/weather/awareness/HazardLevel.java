package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

/**
 * Coarse severity bucket attached to a forecast.
 *
 * <p>
 * The ordinal order is meaningful: {@code NONE < LOW < MEDIUM < HIGH}. Callers should use
 * {@link #isAtLeast(HazardLevel)}
 * instead of comparing ordinals directly so the ordering stays internal.
 * </p>
 */
public enum HazardLevel {

    NONE,
    LOW,
    MEDIUM,
    HIGH;

    /** Returns true when this level is equal to or more severe than {@code other}. */
    public boolean isAtLeast(HazardLevel other) {
        return other == null || ordinal() >= other.ordinal();
    }
}
