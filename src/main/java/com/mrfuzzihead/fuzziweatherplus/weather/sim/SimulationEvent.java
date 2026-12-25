package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Immutable lifecycle event used by tests, diagnostics and a future trace lab. */
public final class SimulationEvent {

    public enum Type {
        SPAWNED,
        MERGED,
        DISSIPATED,
        SPLIT,
        TORNADO_GENESIS,
        TORNADO_STAGE,
        TORNADO_DISSIPATED
    }

    public final Type type;
    public final double timeSeconds;
    public final long stormId;
    public final long otherStormId;
    public final double x;
    public final double z;
    public final String detail;

    public SimulationEvent(Type type, double timeSeconds, long stormId, long otherStormId, double x, double z,
        String detail) {
        this.type = type;
        this.timeSeconds = timeSeconds;
        this.stormId = stormId;
        this.otherStormId = otherStormId;
        this.x = x;
        this.z = z;
        this.detail = detail;
    }

    public boolean isMerge() {
        return type == Type.MERGED;
    }

    public boolean isSplit() {
        return type == Type.SPLIT;
    }

    public boolean isTornado() {
        return type == Type.TORNADO_GENESIS || type == Type.TORNADO_STAGE || type == Type.TORNADO_DISSIPATED;
    }
}
