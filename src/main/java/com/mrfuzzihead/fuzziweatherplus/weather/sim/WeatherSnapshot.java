package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;

/** Portable state for one dimension's prototype weather simulation. */
public final class WeatherSnapshot {

    public final long seed;
    public final double timeSeconds;
    public final long nextStormId;
    public final double secondsUntilSpawn;
    public final long spawnRandomState;
    public final double boundaryCollisionCooldownSeconds;
    public final List<StormSnapshot> storms;
    public final List<ColdPool.Snapshot> coldPools;
    public final long nextTornadoId;
    public final List<Tornado.Snapshot> tornados;
    public final long nextLightningId;
    public final long lightningCount;
    public final long intraCloudCount;
    public final long cloudToCloudCount;
    public final long cloudToGroundCount;
    public final List<LightningStrike.Snapshot> lightningStrikes;
    public final StormClimatologyModel.Snapshot climatology;

    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, List<StormSnapshot> storms) {
        this(seed, timeSeconds, nextStormId, secondsUntilSpawn, spawnRandomState, 0.0D, storms, null);
    }

    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, double boundaryCollisionCooldownSeconds, List<StormSnapshot> storms) {
        this(
            seed,
            timeSeconds,
            nextStormId,
            secondsUntilSpawn,
            spawnRandomState,
            boundaryCollisionCooldownSeconds,
            storms,
            null);
    }

    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, double boundaryCollisionCooldownSeconds, List<StormSnapshot> storms,
        List<ColdPool.Snapshot> coldPools) {
        this(
            seed,
            timeSeconds,
            nextStormId,
            secondsUntilSpawn,
            spawnRandomState,
            boundaryCollisionCooldownSeconds,
            storms,
            coldPools,
            1L,
            null);
    }

    /** Full constructor including the tornado stream identity and active tornado snapshots. */
    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, double boundaryCollisionCooldownSeconds, List<StormSnapshot> storms,
        List<ColdPool.Snapshot> coldPools, long nextTornadoId, List<Tornado.Snapshot> tornados) {
        this(
            seed,
            timeSeconds,
            nextStormId,
            secondsUntilSpawn,
            spawnRandomState,
            boundaryCollisionCooldownSeconds,
            storms,
            coldPools,
            nextTornadoId,
            tornados,
            1L,
            0L,
            0L,
            0L,
            0L,
            null);
    }

    /** Full constructor including tornado and lightning sequence/count/strike snapshots. */
    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, double boundaryCollisionCooldownSeconds, List<StormSnapshot> storms,
        List<ColdPool.Snapshot> coldPools, long nextTornadoId, List<Tornado.Snapshot> tornados, long nextLightningId,
        long lightningCount, long intraCloudCount, long cloudToCloudCount, long cloudToGroundCount,
        List<LightningStrike.Snapshot> lightningStrikes) {
        this(
            seed,
            timeSeconds,
            nextStormId,
            secondsUntilSpawn,
            spawnRandomState,
            boundaryCollisionCooldownSeconds,
            storms,
            coldPools,
            nextTornadoId,
            tornados,
            nextLightningId,
            lightningCount,
            intraCloudCount,
            cloudToCloudCount,
            cloudToGroundCount,
            lightningStrikes,
            null);
    }

    /** Full constructor including optional M6.3c climatology statistics. */
    public WeatherSnapshot(long seed, double timeSeconds, long nextStormId, double secondsUntilSpawn,
        long spawnRandomState, double boundaryCollisionCooldownSeconds, List<StormSnapshot> storms,
        List<ColdPool.Snapshot> coldPools, long nextTornadoId, List<Tornado.Snapshot> tornados, long nextLightningId,
        long lightningCount, long intraCloudCount, long cloudToCloudCount, long cloudToGroundCount,
        List<LightningStrike.Snapshot> lightningStrikes, StormClimatologyModel.Snapshot climatology) {
        this.seed = seed;
        this.timeSeconds = timeSeconds;
        this.nextStormId = nextStormId;
        this.secondsUntilSpawn = secondsUntilSpawn;
        this.spawnRandomState = spawnRandomState;
        this.boundaryCollisionCooldownSeconds = boundaryCollisionCooldownSeconds;
        this.storms = storms == null ? Collections.<StormSnapshot>emptyList()
            : Collections.unmodifiableList(new ArrayList<StormSnapshot>(storms));
        this.coldPools = coldPools == null ? Collections.<ColdPool.Snapshot>emptyList()
            : Collections.unmodifiableList(new ArrayList<ColdPool.Snapshot>(coldPools));
        this.nextTornadoId = Math.max(1L, nextTornadoId);
        this.tornados = tornados == null ? Collections.<Tornado.Snapshot>emptyList()
            : Collections.unmodifiableList(new ArrayList<Tornado.Snapshot>(tornados));
        this.nextLightningId = Math.max(1L, nextLightningId);
        this.lightningCount = Math.max(0L, lightningCount);
        this.intraCloudCount = Math.max(0L, intraCloudCount);
        this.cloudToCloudCount = Math.max(0L, cloudToCloudCount);
        this.cloudToGroundCount = Math.max(0L, cloudToGroundCount);
        this.lightningStrikes = lightningStrikes == null ? Collections.<LightningStrike.Snapshot>emptyList()
            : Collections.unmodifiableList(new ArrayList<LightningStrike.Snapshot>(lightningStrikes));
        this.climatology = climatology;
    }
}
