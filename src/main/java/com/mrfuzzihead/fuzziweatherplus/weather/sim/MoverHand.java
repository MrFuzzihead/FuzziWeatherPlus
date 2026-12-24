package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Preferred storm-mover hand derived from low-level storm-relative helicity. */
public enum MoverHand {

    NONE,
    RIGHT,
    LEFT;

    public MoverHand opposite() {
        switch (this) {
            case RIGHT:
                return LEFT;
            case LEFT:
                return RIGHT;
            case NONE:
            default:
                return NONE;
        }
    }

    public static MoverHand sanitizeOrdinal(int ordinal) {
        MoverHand[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return NONE;
        return values[ordinal];
    }

    public static MoverHand fromOrdinal(int ordinal) {
        return sanitizeOrdinal(ordinal);
    }
}
