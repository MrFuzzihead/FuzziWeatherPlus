package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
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
            double boundaryCollisionCooldownSeconds = tag.hasKey("boundaryCollisionCooldown")
                ? tag.getDouble("boundaryCollisionCooldown")
                : 0.0D;
            NBTTagList stormTags = tag.getTagList("storms", 10);
            List<StormSnapshot> storms = new ArrayList<StormSnapshot>();
            for (int i = 0; i < stormTags.tagCount(); i++) {
                storms.add(readStorm(stormTags.getCompoundTagAt(i)));
            }
            snapshot = new WeatherSnapshot(
                seed,
                timeSeconds,
                nextStormId,
                secondsUntilSpawn,
                spawnRandomState,
                boundaryCollisionCooldownSeconds,
                storms);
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
        tag.setDouble("boundaryCollisionCooldown", snapshot.boundaryCollisionCooldownSeconds);
        NBTTagList storms = new NBTTagList();
        for (StormSnapshot storm : snapshot.storms) {
            storms.appendTag(writeStorm(storm));
        }
        tag.setTag("storms", storms);
    }

    private static StormSnapshot readStorm(NBTTagCompound tag) {
        return new StormSnapshot(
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
        return tag;
    }
}
