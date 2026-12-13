package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

/** Maps server and client storm state into the pure forecast track shape. */
public final class StormTrackFactory {

    private StormTrackFactory() {}

    public static StormTrack fromSynced(SyncedStorm storm) {
        if (storm == null) return null;
        return new StormTrack(
            storm.id,
            storm.x,
            storm.z,
            storm.velocityXMps,
            storm.velocityZMps,
            storm.radius,
            storm.intensity,
            storm.mode,
            storm.stage,
            storm.precipitationType,
            storm.remainingSeconds,
            storm.hazard,
            storm.simulated);
    }

    public static StormTrack fromStorm(Storm storm) {
        if (storm == null) return null;
        return new StormTrack(
            storm.id(),
            storm.x(),
            storm.z(),
            storm.vxBlocksPerSecond(),
            storm.vzBlocksPerSecond(),
            storm.radiusMeters(),
            (float) storm.intensity(),
            storm.mode(),
            storm.stage(),
            storm.precipitationType(),
            storm.remainingSeconds(),
            (float) Math.max(storm.intensity(), storm.hailIntensity()),
            storm.simulated());
    }
}
