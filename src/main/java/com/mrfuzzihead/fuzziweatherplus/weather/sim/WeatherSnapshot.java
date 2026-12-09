package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Portable state for one dimension's prototype weather simulation. */
public final class WeatherSnapshot {

    public final long seed;
    public final double timeSeconds;
    public final long nextStormId;
    public final double secondsUntilSpawn;
    public final long spawnRandomState;
    public final List<StormSnapshot> storms;

    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, List<StormSnapshot> storms) {
        this.seed = seed;
        this.timeSeconds = timeSeconds;
        this.nextStormId = nextStormId;
        this.secondsUntilSpawn = secondsUntilSpawn;
        this.spawnRandomState = spawnRandomState;
        this.storms = Collections.unmodifiableList(new ArrayList<StormSnapshot>(storms));
    }
}
