package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Deterministic supercell precipitation/morphology subtype proxy (not a full cloud model). */
public enum StormSubtype {

    NONE,
    LP,
    CLASSIC,
    HP;

    public boolean isSupercellSubtype() {
        return this == LP || this == CLASSIC || this == HP;
    }
}
