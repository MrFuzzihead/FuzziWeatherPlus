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
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEvolution;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornadogenesis;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WindVector;

/** NBT-backed persistence for one dimension's prototype weather runtime. */
public final class WeatherSavedData extends WorldSavedData {

    private static final int VERSION = 3;
    private static final int TORNADO_LESS_VERSION = 2;
    private static final int LEGACY_VERSION = 1;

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
            int version = tag.getInteger("version");
            if (version != VERSION && version != TORNADO_LESS_VERSION && version != LEGACY_VERSION) {
                FuzziWeatherPlus.LOG.warn("Unknown weather save version {}; starting dry", version);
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
            long nextTornadoId = tag.hasKey("nextTornadoId") ? tag.getLong("nextTornadoId") : 1L;
            List<Tornado.Snapshot> tornados = new ArrayList<Tornado.Snapshot>();
            if (tag.hasKey("tornadoes")) {
                NBTTagList tornadoTags = tag.getTagList("tornadoes", 10);
                for (int i = 0; i < tornadoTags.tagCount(); i++) {
                    tornados.add(readTornado(tornadoTags.getCompoundTagAt(i)));
                }
            }
            snapshot = new WeatherSnapshot(
                seed,
                timeSeconds,
                nextStormId,
                secondsUntilSpawn,
                spawnRandomState,
                0.0D,
                storms,
                pools,
                nextTornadoId,
                tornados);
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
        tag.setLong("nextTornadoId", snapshot.nextTornadoId);
        NBTTagList tornadoes = new NBTTagList();
        for (Tornado.Snapshot tornado : snapshot.tornados) tornadoes.appendTag(writeTornado(tornado));
        tag.setTag("tornadoes", tornadoes);
    }

    private static Tornadogenesis.Snapshot readTornadogenesis(NBTTagCompound tag) {
        return new Tornadogenesis.Snapshot(
            tag.getDouble("dwellSeconds"),
            tag.getDouble("cooldownSeconds"),
            tag.getInteger("spawnedCount"),
            tag.getBoolean("pendingRequest"),
            tag.getDouble("configuredCooldownSeconds"));
    }

    private static NBTTagCompound writeTornadogenesis(Tornadogenesis.Snapshot genesis) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("dwellSeconds", genesis.dwellSeconds);
        tag.setDouble("cooldownSeconds", genesis.cooldownSeconds);
        tag.setInteger("spawnedCount", genesis.spawnedCount);
        tag.setBoolean("pendingRequest", genesis.pendingRequest);
        tag.setDouble("configuredCooldownSeconds", genesis.configuredCooldownSeconds);
        return tag;
    }

    private static Tornado.Snapshot readTornado(NBTTagCompound tag) {
        TornadoStage stage = tag.hasKey("stage") ? TornadoStage.valueOf(tag.getString("stage")) : TornadoStage.NASCENT;
        return new Tornado.Snapshot(
            tag.getLong("id"),
            tag.getLong("parentStormId"),
            tag.getDouble("x"),
            tag.getDouble("z"),
            tag.getDouble("vx"),
            tag.getDouble("vz"),
            tag.getDouble("age"),
            stage,
            tag.getDouble("stageSeconds"),
            tag.getDouble("conditionSeconds"),
            tag.getDouble("parentLostSeconds"),
            tag.getDouble("strength"),
            tag.getDouble("radius"),
            tag.getDouble("height"),
            tag.getDouble("tiltX"),
            tag.getDouble("tiltZ"),
            tag.getDouble("condensation01"),
            tag.getDouble("windMps"),
            tag.getDouble("peakWindMps"),
            tag.getDouble("forcing01"),
            tag.getDouble("pathDistanceMeters"),
            tag.getDouble("pathPhase"),
            tag.getInteger("transitionCount"),
            tag.getDouble("offscreenSeconds"),
            tag.getDouble("maxLifetimeSeconds"),
            tag.getString("lastReason"),
            tag.getBoolean("finished"),
            tag.getString("finishReason"));
    }

    private static NBTTagCompound writeTornado(Tornado.Snapshot tornado) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", tornado.id);
        tag.setLong("parentStormId", tornado.parentStormId);
        tag.setDouble("x", tornado.x);
        tag.setDouble("z", tornado.z);
        tag.setDouble("vx", tornado.vxBlocksPerSecond);
        tag.setDouble("vz", tornado.vzBlocksPerSecond);
        tag.setDouble("age", tornado.ageSeconds);
        tag.setString("stage", tornado.stage == null ? TornadoStage.NASCENT.name() : tornado.stage.name());
        tag.setDouble("stageSeconds", tornado.stageSeconds);
        tag.setDouble("conditionSeconds", tornado.conditionSeconds);
        tag.setDouble("parentLostSeconds", tornado.parentLostSeconds);
        tag.setDouble("strength", tornado.strength);
        tag.setDouble("radius", tornado.radiusMeters);
        tag.setDouble("height", tornado.heightMeters);
        tag.setDouble("tiltX", tornado.tiltX);
        tag.setDouble("tiltZ", tornado.tiltZ);
        tag.setDouble("condensation01", tornado.condensation01);
        tag.setDouble("windMps", tornado.windMps);
        tag.setDouble("peakWindMps", tornado.peakWindMps);
        tag.setDouble("forcing01", tornado.forcing01);
        tag.setDouble("pathDistanceMeters", tornado.pathDistanceMeters);
        tag.setDouble("pathPhase", tornado.pathPhase);
        tag.setInteger("transitionCount", tornado.transitionCount);
        tag.setDouble("offscreenSeconds", tornado.offscreenSeconds);
        tag.setDouble("maxLifetimeSeconds", tornado.maxLifetimeSeconds);
        tag.setString("lastReason", tornado.lastReason == null ? "" : tornado.lastReason);
        tag.setBoolean("finished", tornado.finished);
        tag.setString("finishReason", tornado.finishReason == null ? "" : tornado.finishReason);
        return tag;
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
        StormMode mode = StormMode.valueOf(tag.getString("mode"));
        StormEvolution.Snapshot evolution = null;
        if (tag.hasKey("evoMode")) {
            evolution = new StormEvolution.Snapshot(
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
        CondensateBudget.Snapshot condensate = null;
        if (tag.hasKey("condensate")) {
            condensate = new CondensateBudget.Snapshot(
                tag.getDouble("condensate"),
                tag.getDouble("precipFlux"),
                tag.getDouble("evapRate"),
                tag.getDouble("loading01"),
                tag.getDouble("downdraft01"),
                tag.getDouble("cumulativeIn"),
                tag.getDouble("cumulativeOut"));
        }
        StormRotation.Snapshot rotation = tag.hasKey("rotation") ? readRotation(tag.getCompoundTag("rotation"))
            : StormRotation.Snapshot.dormant();
        StormKinematics.Snapshot kinematics = tag.hasKey("kinematics")
            ? readKinematics(tag.getCompoundTag("kinematics"))
            : null;
        Tornadogenesis.Snapshot genesis = tag.hasKey("tornadoGenesis")
            ? readTornadogenesis(tag.getCompoundTag("tornadoGenesis"))
            : Tornadogenesis.Snapshot.fresh();
        return new StormSnapshot(
            tag.getLong("id"),
            mode,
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
            tag.hasKey("instability") ? tag.getDouble("instability") : 0.5D,
            evolution,
            condensate,
            tag.hasKey("moverHand") ? MoverHand.valueOf(tag.getString("moverHand")) : MoverHand.NONE,
            tag.getInteger("splitGeneration"),
            tag.getInteger("splitsUsed"),
            tag.getDouble("splitCooldownSeconds"),
            tag.getDouble("kinematicsAgeSeconds"),
            rotation,
            kinematics,
            genesis);
    }

    private static StormRotation.Snapshot readRotation(NBTTagCompound tag) {
        return new StormRotation.Snapshot(
            tag.hasKey("stage") ? StormRotation.Stage.valueOf(tag.getString("stage")) : StormRotation.Stage.NASCENT,
            tag.getDouble("updraftRotation01"),
            tag.getDouble("mesocycloneRadiusMeters"),
            tag.getDouble("tiltX"),
            tag.getDouble("tiltZ"),
            tag.getDouble("occlusion01"),
            tag.getDouble("rfdNotch01"),
            tag.getDouble("hookEcho01"),
            tag.getDouble("wallCloud01"),
            tag.getDouble("inflow01"),
            tag.getDouble("outflow01"),
            tag.getDouble("overshootingTop01"),
            tag.getDouble("forcing01"),
            tag.getDouble("stageSeconds"),
            tag.getDouble("favorableSeconds"),
            tag.getInteger("transitionCount"));
    }

    private static StormKinematics.Snapshot readKinematics(NBTTagCompound tag) {
        return new StormKinematics.Snapshot(
            tag.getBoolean("available"),
            tag.getDouble("profileDepthMeters"),
            readWind(tag, "surfaceWind"),
            readWind(tag, "meanWind0to6"),
            readWind(tag, "shearVector0to6"),
            tag.getDouble("bulkShear0to6Mps"),
            readWind(tag, "meanLow"),
            readWind(tag, "meanUpper"),
            tag.getDouble("directionalShearDegrees"),
            readWind(tag, "bunkersRightMover"),
            readWind(tag, "bunkersLeftMover"),
            tag.getDouble("srhRight01"),
            tag.getDouble("srhRight03"),
            tag.getDouble("srhLeft01"),
            tag.getDouble("srhLeft03"),
            tag.hasKey("preferredHand") ? MoverHand.valueOf(tag.getString("preferredHand")) : MoverHand.NONE,
            tag.getDouble("bunkersDeviationD"));
    }

    private static WindVector readWind(NBTTagCompound tag, String name) {
        if (!tag.hasKey(name)) return WindVector.ZERO;
        NBTTagCompound wind = tag.getCompoundTag(name);
        return new WindVector(wind.getDouble("x"), wind.getDouble("z"));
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
        tag.setString("moverHand", storm.moverHand == null ? MoverHand.NONE.name() : storm.moverHand.name());
        tag.setInteger("splitGeneration", storm.splitGeneration);
        tag.setInteger("splitsUsed", storm.splitsUsed);
        tag.setDouble("splitCooldownSeconds", storm.splitCooldownSeconds);
        tag.setDouble("kinematicsAgeSeconds", storm.kinematicsAgeSeconds);
        if (storm.rotation != null) {
            tag.setTag("rotation", writeRotation(storm.rotation));
        }
        if (storm.kinematics != null) {
            tag.setTag("kinematics", writeKinematics(storm.kinematics));
        }
        if (storm.genesis != null) {
            tag.setTag("tornadoGenesis", writeTornadogenesis(storm.genesis));
        }
        return tag;
    }

    private static NBTTagCompound writeRotation(StormRotation.Snapshot rotation) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("stage", rotation.stage == null ? StormRotation.Stage.NASCENT.name() : rotation.stage.name());
        tag.setDouble("updraftRotation01", rotation.updraftRotation01);
        tag.setDouble("mesocycloneRadiusMeters", rotation.mesocycloneRadiusMeters);
        tag.setDouble("tiltX", rotation.tiltX);
        tag.setDouble("tiltZ", rotation.tiltZ);
        tag.setDouble("occlusion01", rotation.occlusion01);
        tag.setDouble("rfdNotch01", rotation.rfdNotch01);
        tag.setDouble("hookEcho01", rotation.hookEcho01);
        tag.setDouble("wallCloud01", rotation.wallCloud01);
        tag.setDouble("inflow01", rotation.inflow01);
        tag.setDouble("outflow01", rotation.outflow01);
        tag.setDouble("overshootingTop01", rotation.overshootingTop01);
        tag.setDouble("forcing01", rotation.forcing01);
        tag.setDouble("stageSeconds", rotation.stageSeconds);
        tag.setDouble("favorableSeconds", rotation.favorableSeconds);
        tag.setInteger("transitionCount", rotation.transitionCount);
        return tag;
    }

    private static NBTTagCompound writeKinematics(StormKinematics.Snapshot kinematics) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("available", kinematics.available);
        tag.setDouble("profileDepthMeters", kinematics.profileDepthMeters);
        writeWind(tag, "surfaceWind", kinematics.surfaceWind);
        writeWind(tag, "meanWind0to6", kinematics.meanWind0to6);
        writeWind(tag, "shearVector0to6", kinematics.shearVector0to6);
        tag.setDouble("bulkShear0to6Mps", kinematics.bulkShear0to6Mps);
        writeWind(tag, "meanLow", kinematics.meanLow);
        writeWind(tag, "meanUpper", kinematics.meanUpper);
        tag.setDouble("directionalShearDegrees", kinematics.directionalShearDegrees);
        writeWind(tag, "bunkersRightMover", kinematics.bunkersRightMover);
        writeWind(tag, "bunkersLeftMover", kinematics.bunkersLeftMover);
        tag.setDouble("srhRight01", kinematics.srhRight01);
        tag.setDouble("srhRight03", kinematics.srhRight03);
        tag.setDouble("srhLeft01", kinematics.srhLeft01);
        tag.setDouble("srhLeft03", kinematics.srhLeft03);
        tag.setString(
            "preferredHand",
            kinematics.preferredHand == null ? MoverHand.NONE.name() : kinematics.preferredHand.name());
        tag.setDouble("bunkersDeviationD", kinematics.bunkersDeviationD);
        return tag;
    }

    private static void writeWind(NBTTagCompound tag, String name, WindVector wind) {
        NBTTagCompound windTag = new NBTTagCompound();
        WindVector safe = wind == null ? WindVector.ZERO : wind;
        windTag.setDouble("x", safe.x);
        windTag.setDouble("z", safe.z);
        tag.setTag(name, windTag);
    }
}
