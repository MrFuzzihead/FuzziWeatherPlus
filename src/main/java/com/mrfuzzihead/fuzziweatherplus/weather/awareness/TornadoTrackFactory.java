package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;

/** Maps server and client tornado state into the pure diagnostic {@link TornadoTrack} shape. */
public final class TornadoTrackFactory {

    private TornadoTrackFactory() {}

    /**
     * Maps a live tornado from its coherent snapshot. With no parent supplied, the parent is treated as missing,
     * so the track reports {@code simulated=false}.
     */
    public static TornadoTrack fromTornado(Tornado tornado) {
        return fromTornado(tornado, null);
    }

    /**
     * Maps a live tornado and its linked parent storm. A missing parent ({@code parent == null}) or a paused or
     * inactive parent makes the track report {@code simulated=false} even if the tornado has not been marked
     * offscreen yet.
     */
    public static TornadoTrack fromTornado(Tornado tornado, Storm parent) {
        if (tornado == null) return null;
        Tornado.Snapshot snapshot = tornado.snapshot();
        boolean parentSimulated = parent != null && parent.simulated();
        boolean simulated = snapshot.offscreenSeconds <= 0.0D && !snapshot.finished && parentSimulated;
        return new TornadoTrack(
            snapshot.id,
            snapshot.parentStormId,
            snapshot.x,
            snapshot.z,
            snapshot.vxBlocksPerSecond,
            snapshot.vzBlocksPerSecond,
            snapshot.ageSeconds,
            snapshot.stage,
            (float) snapshot.strength,
            (float) snapshot.radiusMeters,
            (float) snapshot.heightMeters,
            (float) snapshot.condensation01,
            (float) snapshot.windMps,
            (float) snapshot.peakWindMps,
            TornadoIntensity.fromPeakWindMps(snapshot.peakWindMps),
            simulated);
    }

    /** Maps the client-visible transport shape, including its server-authored simulated flag. */
    public static TornadoTrack fromSynced(SyncedTornado tornado) {
        if (tornado == null) return null;
        return new TornadoTrack(
            tornado.id,
            tornado.parentStormId,
            tornado.x,
            tornado.z,
            tornado.velocityXMps,
            tornado.velocityZMps,
            tornado.ageSeconds,
            tornado.stage,
            tornado.strength01,
            tornado.radiusMeters,
            tornado.heightMeters,
            tornado.condensation01,
            tornado.windMps,
            tornado.peakWindMps,
            tornado.efProxy,
            tornado.simulated);
    }
}
