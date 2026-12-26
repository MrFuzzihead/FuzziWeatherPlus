package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/** Warning lifecycle states: newly issued, updated while observed hazard persists, or expired. */
public enum WarningState {
    ISSUED,
    UPDATED,
    EXPIRED
}
