package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastAssimilationRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.ElectrificationState;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.CondensateBudget;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyModel;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEvolution;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSubtype;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornadogenesis;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WindVector;

/** NBT-backed persistence for one dimension's prototype weather runtime. */
public final class WeatherSavedData extends WorldSavedData {

    private static final int VERSION = 4;
    private static final int TORNADO_LESS_VERSION = 2;
    private static final int LEGACY_VERSION = 3;
    private static final int OLDEST_LEGACY_VERSION = 1;

    private WeatherSnapshot snapshot;
    private AtmosphericSnapshot atmosphere;
    private HazardMonitor.Snapshot hazards;
    private WarningMonitor.Snapshot warnings;
    private VerificationMonitor.Snapshot verification;
    private ForecastAssimilationRuntime.Snapshot m63e;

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

    public AtmosphericSnapshot atmosphericSnapshot() {
        return atmosphere;
    }

    public HazardMonitor.Snapshot hazardSnapshot() {
        return hazards;
    }

    public WarningMonitor.Snapshot warningSnapshot() {
        return warnings;
    }

    public VerificationMonitor.Snapshot verificationSnapshot() {
        return verification;
    }

    public ForecastAssimilationRuntime.Snapshot m63eSnapshot() {
        return m63e;
    }

    public void setRuntimeState(AtmosphericSnapshot atmosphere, HazardMonitor.Snapshot hazards,
        WarningMonitor.Snapshot warnings, VerificationMonitor.Snapshot verification) {
        setRuntimeState(atmosphere, hazards, warnings, verification, null);
    }

    public void setRuntimeState(AtmosphericSnapshot atmosphere, HazardMonitor.Snapshot hazards,
        WarningMonitor.Snapshot warnings, VerificationMonitor.Snapshot verification,
        ForecastAssimilationRuntime.Snapshot m63e) {
        this.atmosphere = atmosphere;
        this.hazards = hazards;
        this.warnings = warnings;
        this.verification = verification;
        this.m63e = m63e;
        if (atmosphere != null) this.snapshot = atmosphere.simulation;
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        snapshot = null;
        atmosphere = null;
        hazards = null;
        warnings = null;
        verification = null;
        m63e = null;
        try {
            int version = tag.getInteger("version");
            if (version == VERSION) {
                readRuntime(tag);
                return;
            }
            if (version != LEGACY_VERSION && version != TORNADO_LESS_VERSION && version != OLDEST_LEGACY_VERSION) {
                FuzziWeatherPlus.LOG.warn("Unknown weather save version {}; starting dry", version);
                return;
            }
            snapshot = readSimulation(tag, false);
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Could not read weather save; starting dry", e);
            snapshot = null;
            atmosphere = null;
            hazards = null;
            warnings = null;
            verification = null;
            m63e = null;
        }
    }

    private void readRuntime(NBTTagCompound tag) {
        WeatherSnapshot legacySnapshot = null;
        if (hasTopLevelSimulation(tag)) {
            try {
                WeatherNbtCodec.validateSimulationTopLevel(tag, false);
                legacySnapshot = readSimulation(tag, true);
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not read top-level legacy simulation in version 4 save; preserving independent v4 sections",
                    e);
                legacySnapshot = null;
            }
        }
        this.snapshot = legacySnapshot;

        if (tag.hasKey("atmosphere")) {
            try {
                this.atmosphere = WeatherNbtCodec
                    .readAtmosphericSnapshot(WeatherNbtCodec.requireCompound(tag, "atmosphere", "version 4 save"));
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn("Could not read atmosphere section; restoring it as null", e);
                this.atmosphere = null;
            }
        } else {
            FuzziWeatherPlus.LOG.warn("Weather save version 4 is missing atmosphere; restoring it as null");
        }

        if (tag.hasKey("hazards")) {
            try {
                this.hazards = WeatherNbtCodec
                    .readHazardSnapshot(WeatherNbtCodec.requireCompound(tag, "hazards", "version 4 save"));
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn("Could not read hazards section; restoring it as null", e);
                this.hazards = null;
            }
        } else {
            FuzziWeatherPlus.LOG.warn("Weather save version 4 is missing hazards; restoring it as null");
        }

        if (tag.hasKey("warnings")) {
            try {
                this.warnings = WeatherNbtCodec
                    .readWarningSnapshot(WeatherNbtCodec.requireCompound(tag, "warnings", "version 4 save"));
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn("Could not read warnings section; restoring it as null", e);
                this.warnings = null;
            }
        } else {
            FuzziWeatherPlus.LOG.warn("Weather save version 4 is missing warnings; restoring it as null");
        }

        if (tag.hasKey("verification")) {
            try {
                this.verification = WeatherNbtCodec
                    .readVerificationSnapshot(WeatherNbtCodec.requireCompound(tag, "verification", "version 4 save"));
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn("Could not read verification section; restoring it as null", e);
                this.verification = null;
            }
        } else {
            FuzziWeatherPlus.LOG.warn("Weather save version 4 is missing verification; restoring it as null");
        }

        if (tag.hasKey("m63e")) {
            try {
                this.m63e = WeatherNbtCodec
                    .readM63eSnapshot(WeatherNbtCodec.requireCompound(tag, "m63e", "version 4 save"));
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn("Could not read M6.3e forecast/assimilation section; restoring neutral", e);
                this.m63e = null;
            }
        }
        if (this.atmosphere != null) this.snapshot = this.atmosphere.simulation;
    }

    private static boolean hasTopLevelSimulation(NBTTagCompound tag) {
        return tag.hasKey("seed") || tag.hasKey("timeSeconds")
            || tag.hasKey("nextStormId")
            || tag.hasKey("secondsUntilSpawn")
            || tag.hasKey("spawnRandomState")
            || tag.hasKey("boundaryCollisionCooldownSeconds")
            || tag.hasKey("storms")
            || tag.hasKey("coldPools")
            || tag.hasKey("nextTornadoId")
            || tag.hasKey("tornadoes");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        boolean legacyOnly = atmosphere == null && hazards == null
            && warnings == null
            && verification == null
            && m63e == null;
        if (legacyOnly) {
            if (snapshot == null) return;
            tag.setInteger("version", LEGACY_VERSION);
            writeSimulation(tag, snapshot, false);
            return;
        }
        tag.setInteger("version", VERSION);
        if (snapshot != null) writeSimulation(tag, snapshot, true);
        if (atmosphere != null) tag.setTag("atmosphere", WeatherNbtCodec.writeAtmosphericSnapshot(atmosphere));
        if (hazards != null) tag.setTag("hazards", WeatherNbtCodec.writeHazardSnapshot(hazards));
        if (warnings != null) tag.setTag("warnings", WeatherNbtCodec.writeWarningSnapshot(warnings));
        if (verification != null) {
            tag.setTag("verification", WeatherNbtCodec.writeVerificationSnapshot(verification));
        }
        if (m63e != null) tag.setTag("m63e", WeatherNbtCodec.writeM63eSnapshot(m63e));
    }

    static void writeSimulation(NBTTagCompound tag, WeatherSnapshot snapshot, boolean includeBoundaryCooldown) {
        writeSimulation(tag, snapshot, includeBoundaryCooldown, false);
    }

    static void writeSimulation(NBTTagCompound tag, WeatherSnapshot snapshot, boolean includeBoundaryCooldown,
        boolean includeRotationNullMarker) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        tag.setLong("seed", snapshot.seed);
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setLong("nextStormId", snapshot.nextStormId);
        tag.setDouble("secondsUntilSpawn", snapshot.secondsUntilSpawn);
        tag.setLong("spawnRandomState", snapshot.spawnRandomState);
        if (includeBoundaryCooldown) {
            tag.setDouble("boundaryCollisionCooldownSeconds", snapshot.boundaryCollisionCooldownSeconds);
        }
        NBTTagList storms = new NBTTagList();
        for (StormSnapshot storm : snapshot.storms) {
            NBTTagCompound stormTag = writeStorm(storm);
            if (includeRotationNullMarker) {
                stormTag.setBoolean("rotationNull", storm.rotation == null);
            }
            storms.appendTag(stormTag);
        }
        tag.setTag("storms", storms);
        NBTTagList pools = new NBTTagList();
        for (ColdPool.Snapshot pool : snapshot.coldPools) pools.appendTag(writeColdPool(pool));
        tag.setTag("coldPools", pools);
        tag.setLong("nextTornadoId", snapshot.nextTornadoId);
        NBTTagList tornadoes = new NBTTagList();
        for (Tornado.Snapshot tornado : snapshot.tornados) tornadoes.appendTag(writeTornado(tornado));
        tag.setTag("tornadoes", tornadoes);
        tag.setLong("nextLightningId", snapshot.nextLightningId);
        tag.setLong("lightningCount", snapshot.lightningCount);
        tag.setLong("intraCloudCount", snapshot.intraCloudCount);
        tag.setLong("cloudToCloudCount", snapshot.cloudToCloudCount);
        tag.setLong("cloudToGroundCount", snapshot.cloudToGroundCount);
        NBTTagList lightning = new NBTTagList();
        for (LightningStrike.Snapshot strike : snapshot.lightningStrikes) {
            lightning.appendTag(writeLightningStrike(strike));
        }
        tag.setTag("lightningStrikes", lightning);
        if (snapshot.climatology != null) tag.setTag("climatology", writeClimatology(snapshot.climatology));
    }

    static WeatherSnapshot readSimulation(NBTTagCompound tag, boolean includeBoundaryCooldown) {
        long seed = tag.getLong("seed");
        double timeSeconds = tag.getDouble("timeSeconds");
        long nextStormId = tag.getLong("nextStormId");
        double secondsUntilSpawn = tag.getDouble("secondsUntilSpawn");
        long spawnRandomState = tag.getLong("spawnRandomState");
        double boundaryCooldown = includeBoundaryCooldown && tag.hasKey("boundaryCollisionCooldownSeconds")
            ? tag.getDouble("boundaryCollisionCooldownSeconds")
            : 0.0D;
        NBTTagList stormTags = tag.getTagList("storms", 10);
        List<StormSnapshot> storms = new ArrayList<StormSnapshot>();
        for (int i = 0; i < stormTags.tagCount(); i++) {
            NBTTagCompound stormTag = stormTags.getCompoundTagAt(i);
            StormSnapshot storm = readStorm(stormTag);
            if (includeBoundaryCooldown && stormTag.hasKey("rotationNull", WeatherNbtCodec.TAG_BYTE)
                && stormTag.getBoolean("rotationNull")) {
                storm.rotation = null;
            }
            storms.add(storm);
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
        long nextLightningId = tag.hasKey("nextLightningId") ? tag.getLong("nextLightningId") : 1L;
        long lightningCount = tag.hasKey("lightningCount") ? tag.getLong("lightningCount") : 0L;
        long intraCloudCount = tag.hasKey("intraCloudCount") ? tag.getLong("intraCloudCount") : 0L;
        long cloudToCloudCount = tag.hasKey("cloudToCloudCount") ? tag.getLong("cloudToCloudCount") : 0L;
        long cloudToGroundCount = tag.hasKey("cloudToGroundCount") ? tag.getLong("cloudToGroundCount") : 0L;
        List<LightningStrike.Snapshot> lightningStrikes = new ArrayList<LightningStrike.Snapshot>();
        if (tag.hasKey("lightningStrikes")) {
            NBTTagList lightningTags = tag.getTagList("lightningStrikes", 10);
            int count = Math.min(lightningTags.tagCount(), WeatherNbtCodec.MAX_LIGHTNING_STRIKES);
            for (int i = 0; i < count; i++) {
                lightningStrikes.add(readLightningStrike(lightningTags.getCompoundTagAt(i)));
            }
        }
        StormClimatologyModel.Snapshot climatology = null;
        if (tag.hasKey("climatology", WeatherNbtCodec.TAG_COMPOUND)) {
            climatology = readClimatology(tag.getCompoundTag("climatology"));
        }
        return new WeatherSnapshot(
            seed,
            timeSeconds,
            nextStormId,
            secondsUntilSpawn,
            spawnRandomState,
            boundaryCooldown,
            storms,
            pools,
            nextTornadoId,
            tornados,
            nextLightningId,
            lightningCount,
            intraCloudCount,
            cloudToCloudCount,
            cloudToGroundCount,
            lightningStrikes,
            climatology);
    }

    private static NBTTagCompound writeClimatology(StormClimatologyModel.Snapshot snapshot) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("spawnCount", snapshot.spawnCount);
        tag.setLong("tornadoCount", snapshot.tornadoCount);
        tag.setDouble("intensitySum", snapshot.intensitySum);
        tag.setDouble("hailSum", snapshot.hailSum);
        tag.setDouble("trackDistanceMeters", snapshot.trackDistanceMeters);
        tag.setTag("modeCounts", longListToNbt(snapshot.modeCounts));
        tag.setTag("subtypeCounts", longListToNbt(snapshot.subtypeCounts));
        return tag;
    }

    private static StormClimatologyModel.Snapshot readClimatology(NBTTagCompound tag) {
        long[] modeCounts = nbtToLongArray(tag.getCompoundTag("modeCounts"));
        long[] subtypeCounts = nbtToLongArray(tag.getCompoundTag("subtypeCounts"));
        double intensitySum = tag.getDouble("intensitySum");
        double hailSum = tag.getDouble("hailSum");
        double track = tag.getDouble("trackDistanceMeters");
        if (!Double.isFinite(intensitySum) || !Double.isFinite(hailSum) || !Double.isFinite(track)) {
            throw new IllegalArgumentException("climatology snapshot has non-finite sums");
        }
        return new StormClimatologyModel.Snapshot(
            tag.getLong("spawnCount"),
            tag.getLong("tornadoCount"),
            intensitySum,
            hailSum,
            track,
            modeCounts,
            subtypeCounts);
    }

    private static NBTTagCompound longListToNbt(long[] values) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("length", values == null ? 0 : values.length);
        NBTTagList list = new NBTTagList();
        if (values != null) {
            for (long value : values) list.appendTag(new net.minecraft.nbt.NBTTagLong(value));
        }
        tag.setTag("values", list);
        return tag;
    }

    private static long[] nbtToLongArray(NBTTagCompound tag) {
        int length = Math.max(0, Math.min(64, tag.getInteger("length")));
        NBTTagList list = tag.getTagList("values", WeatherNbtCodec.TAG_LONG);
        int count = Math.min(length, list.tagCount());
        long[] values = new long[length];
        for (int i = 0; i < count; i++) values[i] = (long) list.func_150309_d(i);
        return values;
    }

    private static NBTTagCompound writeLightningPoint(LightningPoint point) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("x", point == null ? 0.0D : point.x);
        tag.setDouble("z", point == null ? 0.0D : point.z);
        tag.setDouble("altitude01", point == null ? 0.0D : point.altitude01);
        return tag;
    }

    private static LightningPoint readLightningPoint(NBTTagCompound tag) {
        return new LightningPoint(tag.getDouble("x"), tag.getDouble("z"), tag.getDouble("altitude01"));
    }

    private static NBTTagCompound writeLightningStrike(LightningStrike.Snapshot strike) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", strike.id);
        tag.setLong("stormId", strike.stormId);
        tag.setString("type", strike.type == null ? LightningType.CLOUD_TO_GROUND.name() : strike.type.name());
        tag.setDouble("x", strike.x);
        tag.setDouble("z", strike.z);
        tag.setDouble("timeSeconds", strike.timeSeconds);
        tag.setDouble("power", strike.power);
        tag.setDouble("startX", strike.startX);
        tag.setDouble("startZ", strike.startZ);
        tag.setDouble("startAltitude01", strike.startAltitude01);
        tag.setDouble("endX", strike.endX);
        tag.setDouble("endZ", strike.endZ);
        tag.setDouble("endAltitude01", strike.endAltitude01);
        NBTTagList channel = new NBTTagList();
        for (LightningPoint point : strike.channel) channel.appendTag(writeLightningPoint(point));
        tag.setTag("channel", channel);
        NBTTagList branches = new NBTTagList();
        for (LightningBranch branch : strike.branches) {
            NBTTagCompound branchTag = new NBTTagCompound();
            NBTTagList points = new NBTTagList();
            for (LightningPoint point : branch.points) points.appendTag(writeLightningPoint(point));
            branchTag.setTag("points", points);
            branches.appendTag(branchTag);
        }
        tag.setTag("branches", branches);
        return tag;
    }

    private static LightningStrike.Snapshot readLightningStrike(NBTTagCompound tag) {
        List<LightningPoint> channel = new ArrayList<LightningPoint>();
        NBTTagList channelTags = tag.getTagList("channel", 10);
        int channelCount = Math.min(channelTags.tagCount(), LightningStrike.MAX_CHANNEL_POINTS);
        for (int i = 0; i < channelCount; i++) {
            channel.add(readLightningPoint(channelTags.getCompoundTagAt(i)));
        }
        List<LightningBranch> branches = new ArrayList<LightningBranch>();
        NBTTagList branchTags = tag.getTagList("branches", 10);
        int branchCount = Math.min(branchTags.tagCount(), LightningStrike.MAX_BRANCHES);
        for (int i = 0; i < branchCount; i++) {
            NBTTagList pointTags = branchTags.getCompoundTagAt(i)
                .getTagList("points", 10);
            List<LightningPoint> points = new ArrayList<LightningPoint>();
            int pointCount = Math.min(pointTags.tagCount(), 32);
            for (int p = 0; p < pointCount; p++) points.add(readLightningPoint(pointTags.getCompoundTagAt(p)));
            branches.add(new LightningBranch(points));
        }
        LightningType type = tag.hasKey("type") ? LightningType.valueOf(tag.getString("type"))
            : LightningType.CLOUD_TO_GROUND;
        return new LightningStrike.Snapshot(
            tag.getLong("id"),
            tag.getLong("stormId"),
            type,
            tag.getDouble("x"),
            tag.getDouble("z"),
            tag.getDouble("timeSeconds"),
            tag.getDouble("power"),
            tag.getDouble("startX"),
            tag.getDouble("startZ"),
            tag.getDouble("startAltitude01"),
            tag.getDouble("endX"),
            tag.getDouble("endZ"),
            tag.getDouble("endAltitude01"),
            channel,
            branches);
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
            tag.getString("finishReason"),
            tag.hasKey("cycleIndex") ? tag.getInteger("cycleIndex") : 1,
            tag.hasKey("occlusion01") ? tag.getDouble("occlusion01") : 0.0D,
            tag.hasKey("vortexCoreRadiusMeters") ? tag.getDouble("vortexCoreRadiusMeters") : 0.0D,
            tag.hasKey("debrisCloudRadiusMeters") ? tag.getDouble("debrisCloudRadiusMeters") : 0.0D,
            tag.hasKey("debugForcingOverride") && Double.isFinite(tag.getDouble("debugForcingOverride"))
                ? tag.getDouble("debugForcingOverride")
                : Double.NaN);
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
        tag.setInteger("cycleIndex", tornado.cycleIndex);
        tag.setDouble("occlusion01", tornado.occlusion01);
        tag.setDouble("vortexCoreRadiusMeters", tornado.vortexCoreRadiusMeters);
        tag.setDouble("debrisCloudRadiusMeters", tornado.debrisCloudRadiusMeters);
        if (Double.isFinite(tornado.debugForcingOverride)) {
            tag.setDouble("debugForcingOverride", tornado.debugForcingOverride);
        }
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
        ElectrificationState electrification = tag.hasKey("lightning")
            ? readElectrification(tag.getCompoundTag("lightning"))
            : ElectrificationState.initial();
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
            genesis,
            electrification,
            tag.hasKey("supercellSubtype") ? StormSubtype.valueOf(tag.getString("supercellSubtype"))
                : StormSubtype.NONE,
            tag.hasKey("anvil01") ? tag.getDouble("anvil01") : 0.0D,
            tag.hasKey("outflow01Fidelity") ? tag.getDouble("outflow01Fidelity") : 0.0D,
            tag.hasKey("overshootingTop01") ? tag.getDouble("overshootingTop01") : 0.0D,
            tag.hasKey("updraft01") ? tag.getDouble("updraft01") : 0.0D,
            tag.hasKey("coldPoolCoupling01") ? tag.getDouble("coldPoolCoupling01") : 0.0D,
            tag.hasKey("precipitationEfficiency01") ? tag.getDouble("precipitationEfficiency01") : 0.0D,
            tag.hasKey("hailSizeMm") ? tag.getDouble("hailSizeMm") : 0.0D,
            tag.hasKey("organizationCoupling01") ? tag.getDouble("organizationCoupling01") : 0.0D);
    }

    private static ElectrificationState readElectrification(NBTTagCompound tag) {
        return new ElectrificationState(
            tag.getDouble("charge01"),
            tag.getDouble("positiveCharge01"),
            tag.getDouble("negativeCharge01"),
            tag.getDouble("separation01"),
            tag.getDouble("lastProduction01"),
            tag.getDouble("flashTimerSeconds"),
            tag.getDouble("flashRatePerSecond"),
            tag.getBoolean("electrified"),
            tag.getLong("flashSequence"),
            tag.getLong("pendingFlashSequence"));
    }

    private static NBTTagCompound writeElectrification(ElectrificationState state) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("charge01", state.charge01);
        tag.setDouble("positiveCharge01", state.positiveCharge01);
        tag.setDouble("negativeCharge01", state.negativeCharge01);
        tag.setDouble("separation01", state.separation01);
        tag.setDouble("lastProduction01", state.lastProduction01);
        tag.setDouble("flashTimerSeconds", state.flashTimerSeconds);
        tag.setDouble("flashRatePerSecond", state.flashRatePerSecond);
        tag.setBoolean("electrified", state.electrified);
        tag.setLong("flashSequence", state.flashSequence);
        tag.setLong("pendingFlashSequence", state.pendingFlashSequence);
        return tag;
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
        tag.setTag(
            "lightning",
            writeElectrification(
                storm.electrification == null ? ElectrificationState.initial() : storm.electrification));
        tag.setString(
            "supercellSubtype",
            storm.supercellSubtype == null ? StormSubtype.NONE.name() : storm.supercellSubtype.name());
        tag.setDouble("anvil01", storm.anvil01);
        tag.setDouble("outflow01Fidelity", storm.outflow01);
        tag.setDouble("overshootingTop01", storm.overshootingTop01);
        tag.setDouble("updraft01", storm.updraft01);
        tag.setDouble("coldPoolCoupling01", storm.coldPoolCoupling01);
        tag.setDouble("precipitationEfficiency01", storm.precipitationEfficiency01);
        tag.setDouble("hailSizeMm", storm.hailSizeMm);
        tag.setDouble("organizationCoupling01", storm.organizationCoupling01);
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
