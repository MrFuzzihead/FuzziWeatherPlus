package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Tornado lifecycle stages, ordered from birth through rope-out.
 *
 * <p>
 * The stage is a bounded presentation and policy label, not a vortex solver. Lifecycle transitions are owned by the
 * deterministic dwell/cooldown state in {@link Tornadogenesis} and later tornado state; callers restoring a snapshot
 * use {@link #sanitizeOrdinal(int)} so an unknown ordinal falls back to the first stage.
 * </p>
 */
public enum TornadoStage {

    NASCENT,
    ORGANIZING,
    MATURE,
    DECAYING,
    ROPE_OUT;

    /** Returns the stage for an ordinal, or {@link #NASCENT} when the ordinal is out of range. */
    public static TornadoStage sanitizeOrdinal(int ordinal) {
        TornadoStage[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return NASCENT;
        return values[ordinal];
    }

    public static TornadoStage fromOrdinal(int ordinal) {
        return sanitizeOrdinal(ordinal);
    }
}
