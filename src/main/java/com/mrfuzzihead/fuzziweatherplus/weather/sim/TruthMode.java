package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** How the prototype projects a localized field onto the global vanilla rain contract. */
public enum TruthMode {
    /** True when at least one observer is under precipitation; strength is the maximum over observers. */
    ANY_ACTIVE_NEAR_OBSERVER,
    /** True when any active storm exists in the field, regardless of observer position. */
    ANY_ACTIVE_SYSTEM
}
