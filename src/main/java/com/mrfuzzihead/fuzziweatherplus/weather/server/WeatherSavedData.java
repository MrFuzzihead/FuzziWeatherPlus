package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.CondensateBudget;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEvolution;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;

/** NBT-backed persistence for one dimension's prototype weather runtime. */
public final class WeatherSavedData extends WorldSavedData {

    private static final int VERSION = 1;

    private WeatherSnapshot snapshot;

    public WeatherSavedData(String name) {
        super(name);
    }

    public static String nameForDimension(int dimension) {
        return "fuzziweatherplus_weather_" + dimension;
    }

    public WeatherSnapshot snapshot() {
        return snapshot;
    }

    public void setSnapshot(WeatherSnapshot snapshot) {
        this.snapshot = snapshot;
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        try {
            if (tag.getInteger("version") != VERSION) {
                FuzziWeatherPlus.LOG.warn("Unknown weather save version {}; starting dry", tag.getInteger("version"));
                snapshot = null;
                return;
            }
            long seed = tag.getLong("seed");
            double timeSeconds = tag.getDouble("timeSeconds");
            long nextStormId = tag.getLong("nextStormId");
            double secondsUntilSpawn = tag.getDouble("secondsUntilSpawn");
            long spawnRandomState = tag.getLong("spawnRandomState");
            NBTTagList stormTags = tag.getTagList("storms", 10);
            List<StormSnapshot> storms = new ArrayList<StormSnapshot>();
            for (int i = 0; i < stormTags.tagCount(); i++) {
                storms.add(readStorm(stormTags.getCompoundTagAt(i)));
            }
            List<ColdPool.Snapshot> pools = new ArrayList<ColdPool.Snapshot>();
            if (tag.hasKey("coldPools")) {
                NBTTagList poolTags = tag.getTagList("coldPools", 10);
                for (int i = 0; i < poolTags.tagCount(); i++) pools.add(readColdPool(poolTags.getCompoundTagAt(i)));
            }
            snapshot = new WeatherSnapshot(
                seed,
                timeSeconds,
                nextStormId,
                secondsUntilSpawn,
                spawnRandomState,
                0.0D,
                storms,
                pools);
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Could not read weather save; starting dry", e);
            snapshot = null;
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        if (snapshot == null) return;
        tag.setInteger("version", VERSION);
        tag.setLong("seed", snapshot.seed);
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setLong("nextStormId", snapshot.nextStormId);
        tag.setDouble("secondsUntilSpawn", snapshot.secondsUntilSpawn);
        tag.setLong("spawnRandomState", snapshot.spawnRandomState);
        NBTTagList storms = new NBTTagList();
        for (StormSnapshot storm : snapshot.storms) {
            storms.appendTag(writeStorm(storm));
        }
        tag.setTag("storms", storms);
        NBTTagList pools = new NBTTagList();
        for (ColdPool.Snapshot pool : snapshot.coldPools) pools.appendTag(writeColdPool(pool));
        tag.setTag("coldPools", pools);
    }

    private static ColdPool.Snapshot readColdPool(NBTTagCompound tag) {
        return new ColdPool.Snapshot(
            tag.getLong("stormId"),
            tag.getDouble("x"),
            tag.getDouble("z"),
            tag.getDouble("radius"),
            tag.getDouble("temperature"),
            tag.getDouble("humidity"),
            tag.getDouble("pressure"),
            tag.getDouble("velocityX"),
            tag.getDouble("velocityZ"),
            tag.getDouble("depth"),
            tag.getDouble("buoyancy"),
            tag.getDouble("leadingEdge"),
            tag.getDouble("precipitation"));
    }

    private static NBTTagCompound writeColdPool(ColdPool.Snapshot pool) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("stormId", pool.stormId);
        tag.setDouble("x", pool.x);
        tag.setDouble("z", pool.z);
        tag.setDouble("radius", pool.radiusMeters);
        tag.setDouble("temperature", pool.temperatureOffsetCelsius);
        tag.setDouble("humidity", pool.humidityOffset);
        tag.setDouble("pressure", pool.pressureOffsetHpa);
        tag.setDouble("velocityX", pool.velocityXMps);
        tag.setDouble("velocityZ", pool.velocityZMps);
        tag.setDouble("depth", pool.depthMeters);
        tag.setDouble("buoyancy", pool.buoyancyDeficit);
        tag.setDouble("leadingEdge", pool.leadingEdgeMps);
        tag.setDouble("precipitation", pool.precipitationRate01);
        return tag;
    }

    private static StormSnapshot readStorm(NBTTagCompound tag) {
        StormSnapshot snapshot = new StormSnapshot(
            tag.getLong("id"),
            StormMode.valueOf(tag.getString("mode")),
            tag.getDouble("x"),
            tag.getDouble("z"),
            tag.getDouble("vx"),
            tag.getDouble("vz"),
            tag.getDouble("windX"),
            tag.getDouble("windZ"),
            tag.getDouble("age"),
            tag.getDouble("lifetime"),
            tag.getDouble("targetRadius"),
            tag.getDouble("peakIntensity"),
            tag.getDouble("radius"),
            tag.getDouble("intensity"),
            tag.getDouble("moisture"),
            tag.getDouble("phaseOffset"),
            tag.hasKey("precipitationType") ? PrecipitationType.valueOf(tag.getString("precipitationType"))
                : PrecipitationType.RAIN,
            LifecycleStage.valueOf(tag.getString("stage")),
            tag.getInteger("mergeCount"),
            tag.getBoolean("active"),
            tag.getLong("mergedIntoId"),
            tag.getDouble("lowMoistureSeconds"),
            tag.getBoolean("dryDissipationStarted"),
            tag.getDouble("offscreenSeconds"),
            tag.hasKey("instability") ? tag.getDouble("instability") : 0.5D);
        if (tag.hasKey("evoMode")) {
            snapshot.evolution = new StormEvolution.Snapshot(
                StormMode.valueOf(tag.getString("evoMode")),
                tag.getDouble("evoDwell"),
                tag.getDouble("evoOrg"),
                tag.getDouble("evoBow"),
                tag.getDouble("evoRear"),
                tag.getDouble("evoSwathLength"),
                tag.getDouble("evoSwathPeak"),
                tag.getDouble("evoDensityCurrent"),
                tag.getInteger("evoTransitions"),
                tag.getString("evoReason"));
        }
        if (tag.hasKey("condensate")) {
            snapshot.condensate = new CondensateBudget.Snapshot(
                tag.getDouble("condensate"),
                tag.getDouble("precipFlux"),
                tag.getDouble("evapRate"),
                tag.getDouble("loading01"),
                tag.getDouble("downdraft01"),
                tag.getDouble("cumulativeIn"),
                tag.getDouble("cumulativeOut"));
        }
        return snapshot;
    }

    private static NBTTagCompound writeStorm(StormSnapshot storm) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", storm.id);
        tag.setString("mode", storm.mode.name());
        tag.setDouble("x", storm.x);
        tag.setDouble("z", storm.z);
        tag.setDouble("vx", storm.vxBlocksPerSecond);
        tag.setDouble("vz", storm.vzBlocksPerSecond);
        tag.setDouble("windX", storm.windXMps);
        tag.setDouble("windZ", storm.windZMps);
        tag.setDouble("age", storm.ageSeconds);
        tag.setDouble("lifetime", storm.lifetimeSeconds);
        tag.setDouble("targetRadius", storm.targetRadiusMeters);
        tag.setDouble("peakIntensity", storm.peakIntensity);
        tag.setDouble("radius", storm.radiusMeters);
        tag.setDouble("intensity", storm.intensity);
        tag.setDouble("moisture", storm.moisture);
        tag.setDouble("phaseOffset", storm.phaseOffset);
        tag.setString("precipitationType", storm.precipitationType.name());
        tag.setString("stage", storm.stage.name());
        tag.setInteger("mergeCount", storm.mergeCount);
        tag.setBoolean("active", storm.active);
        tag.setLong("mergedIntoId", storm.mergedIntoId);
        tag.setDouble("lowMoistureSeconds", storm.lowMoistureSeconds);
        tag.setBoolean("dryDissipationStarted", storm.dryDissipationStarted);
        tag.setDouble("offscreenSeconds", storm.offscreenSeconds);
        tag.setDouble("instability", storm.instability);
        if (storm.evolution != null) {
            tag.setString("evoMode", storm.evolution.mode.name());
            tag.setDouble("evoDwell", storm.evolution.dwellSeconds);
            tag.setDouble("evoOrg", storm.evolution.organization01);
            tag.setDouble("evoBow", storm.evolution.bowApex01);
            tag.setDouble("evoRear", storm.evolution.rearInflowNotch01);
            tag.setDouble("evoSwathLength", storm.evolution.windSwathLengthMeters);
            tag.setDouble("evoSwathPeak", storm.evolution.windSwathPeakMps);
            tag.setDouble("evoDensityCurrent", storm.evolution.densityCurrentSpeedMps);
            tag.setInteger("evoTransitions", storm.evolution.transitionCount);
            tag.setString("evoReason", storm.evolution.lastReason);
        }
        if (storm.condensate != null) {
            tag.setDouble("condensate", storm.condensate.condensate);
            tag.setDouble("precipFlux", storm.condensate.precipitationFlux);
            tag.setDouble("evapRate", storm.condensate.evaporationRate);
            tag.setDouble("loading01", storm.condensate.loading01);
            tag.setDouble("downdraft01", storm.condensate.downdraft01);
            tag.setDouble("cumulativeIn", storm.condensate.cumulativeIn);
            tag.setDouble("cumulativeOut", storm.condensate.cumulativeOut);
        }
        return tag;
    }
}
