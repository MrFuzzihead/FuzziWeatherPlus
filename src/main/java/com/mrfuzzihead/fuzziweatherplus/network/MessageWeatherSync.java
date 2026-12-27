package com.mrfuzzihead.fuzziweatherplus.network;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSubtype;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Production-facing storm and atmosphere shape sync. The full moisture grid is never sent. */
public class MessageWeatherSync implements IMessage {

    public static final byte CLEAR = 0;
    public static final byte SNAPSHOT = 1;
    private static final int MAX_STORMS = 64;
    public static final int MAX_LIGHTNING = 32;

    public byte action;
    public int dimension;
    public float coreFraction;
    public List<SyncedStorm> storms = new ArrayList<SyncedStorm>();
    public SyncedAtmosphere atmosphere = SyncedAtmosphere.empty();
    public List<SyncedLightning> lightning = new ArrayList<SyncedLightning>();

    public MessageWeatherSync() {}

    public MessageWeatherSync(byte action, int dimension, float coreFraction, List<SyncedStorm> storms) {
        this(action, dimension, coreFraction, storms, SyncedAtmosphere.empty(), new ArrayList<SyncedLightning>());
    }

    public MessageWeatherSync(byte action, int dimension, float coreFraction, List<SyncedStorm> storms,
        SyncedAtmosphere atmosphere, List<SyncedLightning> lightning) {
        this.action = action;
        this.dimension = dimension;
        this.coreFraction = coreFraction;
        this.storms = storms == null ? new ArrayList<SyncedStorm>() : storms;
        this.atmosphere = atmosphere == null ? SyncedAtmosphere.empty() : atmosphere;
        this.lightning = lightning == null ? new ArrayList<SyncedLightning>() : lightning;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        action = buf.readByte();
        dimension = buf.readInt();
        coreFraction = buf.readFloat();
        int count = buf.readUnsignedByte();
        if (count > MAX_STORMS) throw new IllegalArgumentException("too many synced storms: " + count);
        storms = new ArrayList<SyncedStorm>(count);
        for (int i = 0; i < count; i++) {
            long id = buf.readLong();
            double x = buf.readDouble();
            double z = buf.readDouble();
            double radius = buf.readDouble();
            float intensity = buf.readFloat();
            PrecipitationType type = readEnum(buf, PrecipitationType.values());
            StormMode mode = readEnum(buf, StormMode.values());
            float hail = buf.readFloat();
            float elongation = buf.readFloat();
            float orientation = buf.readFloat();
            LifecycleStage stage = readEnum(buf, LifecycleStage.values());
            double velocityX = buf.readFloat();
            double velocityZ = buf.readFloat();
            double remaining = buf.readFloat();
            float hazard = buf.readFloat();
            boolean simulated = buf.readBoolean();
            float organization = buf.readFloat();
            float bowApex = buf.readFloat();
            float rearInflow = buf.readFloat();
            double swathLength = buf.readDouble();
            double swathPeak = buf.readDouble();
            MoverHand moverHand = readEnum(buf, MoverHand.values());
            StormRotation.Stage mesocycloneStage = readEnum(buf, StormRotation.Stage.values());
            float updraftRotation = buf.readFloat();
            float mesocycloneRadius = buf.readFloat();
            float tiltX = buf.readFloat();
            float tiltZ = buf.readFloat();
            float occlusion = buf.readFloat();
            float rfdNotch = buf.readFloat();
            float hookEcho = buf.readFloat();
            float wallCloud = buf.readFloat();
            float inflow = buf.readFloat();
            float outflow = buf.readFloat();
            float overshootingTop = buf.readFloat();
            boolean electrified = buf.readBoolean();
            float electrificationCharge = buf.readFloat();
            float chargeSeparation = buf.readFloat();
            float lightningFlashRate = buf.readFloat();
            StormSubtype supercellSubtype = readEnum(buf, StormSubtype.values());
            float anvil01 = buf.readFloat();
            float coldPoolCoupling01 = buf.readFloat();
            float precipitationEfficiency01 = buf.readFloat();
            float hailSizeMm = buf.readFloat();
            storms.add(
                new SyncedStorm(
                    id,
                    x,
                    z,
                    radius,
                    intensity,
                    type,
                    mode,
                    hail,
                    elongation,
                    orientation,
                    stage,
                    velocityX,
                    velocityZ,
                    remaining,
                    hazard,
                    simulated,
                    organization,
                    bowApex,
                    rearInflow,
                    swathLength,
                    swathPeak,
                    moverHand,
                    mesocycloneStage,
                    updraftRotation,
                    mesocycloneRadius,
                    tiltX,
                    tiltZ,
                    occlusion,
                    rfdNotch,
                    hookEcho,
                    wallCloud,
                    inflow,
                    outflow,
                    overshootingTop,
                    electrified,
                    electrificationCharge,
                    chargeSeparation,
                    lightningFlashRate,
                    supercellSubtype,
                    anvil01,
                    coldPoolCoupling01,
                    precipitationEfficiency01,
                    hailSizeMm));
        }
        atmosphere = readAtmosphere(buf);
        int lightningCount = buf.readUnsignedByte();
        if (lightningCount > MAX_LIGHTNING) {
            throw new IllegalArgumentException("too many synced lightning strikes: " + lightningCount);
        }
        lightning = new ArrayList<SyncedLightning>(lightningCount);
        for (int i = 0; i < lightningCount; i++) {
            long stormId = buf.readLong();
            double x = buf.readDouble();
            double z = buf.readDouble();
            double power = buf.readDouble();
            double timeSeconds = buf.readDouble();
            long id = buf.readLong();
            LightningType type = readEnum(buf, LightningType.values());
            double startX = buf.readDouble();
            double startZ = buf.readDouble();
            double startAltitude = buf.readDouble();
            double endX = buf.readDouble();
            double endZ = buf.readDouble();
            double endAltitude = buf.readDouble();
            int channelCount = buf.readUnsignedByte();
            if (channelCount > LightningStrike.MAX_CHANNEL_POINTS) {
                throw new IllegalArgumentException("too many lightning channel points: " + channelCount);
            }
            List<LightningPoint> channel = new ArrayList<LightningPoint>(channelCount);
            for (int p = 0; p < channelCount; p++) {
                channel.add(new LightningPoint(buf.readDouble(), buf.readDouble(), buf.readDouble()));
            }
            int branchCount = buf.readUnsignedByte();
            if (branchCount > LightningStrike.MAX_BRANCHES) {
                throw new IllegalArgumentException("too many lightning branches: " + branchCount);
            }
            List<LightningBranch> branches = new ArrayList<LightningBranch>(branchCount);
            for (int b = 0; b < branchCount; b++) {
                int pointCount = buf.readUnsignedByte();
                if (pointCount > LightningStrike.MAX_CHANNEL_POINTS) {
                    throw new IllegalArgumentException("too many lightning branch points: " + pointCount);
                }
                List<LightningPoint> points = new ArrayList<LightningPoint>(pointCount);
                for (int p = 0; p < pointCount; p++) {
                    points.add(new LightningPoint(buf.readDouble(), buf.readDouble(), buf.readDouble()));
                }
                branches.add(new LightningBranch(points));
            }
            lightning.add(
                new SyncedLightning(
                    id,
                    stormId,
                    type,
                    x,
                    z,
                    power,
                    timeSeconds,
                    startX,
                    startZ,
                    startAltitude,
                    endX,
                    endZ,
                    endAltitude,
                    channel,
                    branches));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(action);
        buf.writeInt(dimension);
        buf.writeFloat(coreFraction);
        int count = Math.min(MAX_STORMS, storms == null ? 0 : storms.size());
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            SyncedStorm storm = storms.get(i);
            buf.writeLong(storm.id);
            buf.writeDouble(storm.x);
            buf.writeDouble(storm.z);
            buf.writeDouble(storm.radius);
            buf.writeFloat(storm.intensity);
            buf.writeByte(storm.precipitationType.ordinal());
            buf.writeByte(storm.mode.ordinal());
            buf.writeFloat(storm.hail);
            buf.writeFloat(storm.elongation);
            buf.writeFloat(storm.orientation);
            buf.writeByte(storm.stage.ordinal());
            buf.writeFloat((float) storm.velocityXMps);
            buf.writeFloat((float) storm.velocityZMps);
            buf.writeFloat((float) storm.remainingSeconds);
            buf.writeFloat(storm.hazard);
            buf.writeBoolean(storm.simulated);
            buf.writeFloat(storm.organization01);
            buf.writeFloat(storm.bowApex01);
            buf.writeFloat(storm.rearInflowNotch01);
            buf.writeDouble(storm.windSwathLengthMeters);
            buf.writeDouble(storm.windSwathPeakMps);
            buf.writeByte(storm.moverHand.ordinal());
            buf.writeByte(storm.mesocycloneStage.ordinal());
            buf.writeFloat(storm.updraftRotation01);
            buf.writeFloat(storm.mesocycloneRadiusMeters);
            buf.writeFloat(storm.tiltX);
            buf.writeFloat(storm.tiltZ);
            buf.writeFloat(storm.occlusion01);
            buf.writeFloat(storm.rfdNotch01);
            buf.writeFloat(storm.hookEcho01);
            buf.writeFloat(storm.wallCloud01);
            buf.writeFloat(storm.inflow01);
            buf.writeFloat(storm.outflow01);
            buf.writeFloat(storm.overshootingTop01);
            buf.writeBoolean(storm.electrified);
            buf.writeFloat(storm.electrificationCharge01);
            buf.writeFloat(storm.chargeSeparation01);
            buf.writeFloat(storm.lightningFlashRate);
            buf.writeByte(storm.supercellSubtype == null ? 0 : storm.supercellSubtype.ordinal());
            buf.writeFloat(storm.anvil01);
            buf.writeFloat(storm.coldPoolCoupling01);
            buf.writeFloat(storm.precipitationEfficiency01);
            buf.writeFloat(storm.hailSizeMm);
        }
        writeAtmosphere(buf, atmosphere);
        int lightningCount = Math.min(MAX_LIGHTNING, lightning == null ? 0 : lightning.size());
        buf.writeByte(lightningCount);
        for (int i = 0; i < lightningCount; i++) {
            SyncedLightning strike = lightning.get(i);
            buf.writeLong(strike.stormId);
            buf.writeDouble(strike.x);
            buf.writeDouble(strike.z);
            buf.writeDouble(strike.power);
            buf.writeDouble(strike.timeSeconds);
            buf.writeLong(strike.id);
            buf.writeByte(strike.type.ordinal());
            buf.writeDouble(strike.startX);
            buf.writeDouble(strike.startZ);
            buf.writeDouble(strike.startAltitude01);
            buf.writeDouble(strike.endX);
            buf.writeDouble(strike.endZ);
            buf.writeDouble(strike.endAltitude01);
            int channelCount = Math.min(LightningStrike.MAX_CHANNEL_POINTS, strike.channel.size());
            buf.writeByte(channelCount);
            for (int p = 0; p < channelCount; p++) {
                LightningPoint point = strike.channel.get(p);
                buf.writeDouble(point.x);
                buf.writeDouble(point.z);
                buf.writeDouble(point.altitude01);
            }
            int branchCount = Math.min(LightningStrike.MAX_BRANCHES, strike.branches.size());
            buf.writeByte(branchCount);
            for (int b = 0; b < branchCount; b++) {
                LightningBranch branch = strike.branches.get(b);
                int pointCount = Math.min(LightningStrike.MAX_CHANNEL_POINTS, branch.points.size());
                buf.writeByte(pointCount);
                for (int p = 0; p < pointCount; p++) {
                    LightningPoint point = branch.points.get(p);
                    buf.writeDouble(point.x);
                    buf.writeDouble(point.z);
                    buf.writeDouble(point.altitude01);
                }
            }
        }
    }

    private static void writeAtmosphere(ByteBuf buf, SyncedAtmosphere atmosphere) {
        int fronts = Math.min(SyncedAtmosphere.MAX_FRONTS, atmosphere.fronts.size());
        buf.writeByte(fronts);
        for (int i = 0; i < fronts; i++) {
            SyncedAtmosphere.Front front = atmosphere.fronts.get(i);
            buf.writeLong(front.id);
            buf.writeDouble(front.x);
            buf.writeDouble(front.z);
            buf.writeDouble(front.directionX);
            buf.writeDouble(front.directionZ);
            buf.writeDouble(front.widthMeters);
            buf.writeDouble(front.halfLengthMeters);
            buf.writeFloat((float) front.strength);
            buf.writeBoolean(front.cold);
        }
        int pools = Math.min(SyncedAtmosphere.MAX_COLD_POOLS, atmosphere.coldPools.size());
        buf.writeByte(pools);
        for (int i = 0; i < pools; i++) {
            SyncedAtmosphere.ColdPool pool = atmosphere.coldPools.get(i);
            buf.writeLong(pool.id);
            buf.writeDouble(pool.x);
            buf.writeDouble(pool.z);
            buf.writeDouble(pool.radiusMeters);
            buf.writeFloat((float) pool.strength);
        }
        int pressures = Math.min(SyncedAtmosphere.MAX_PRESSURE_SYSTEMS, atmosphere.pressures.size());
        buf.writeByte(pressures);
        for (int i = 0; i < pressures; i++) {
            SyncedAtmosphere.Pressure pressure = atmosphere.pressures.get(i);
            buf.writeLong(pressure.id);
            buf.writeDouble(pressure.x);
            buf.writeDouble(pressure.z);
            buf.writeDouble(pressure.radiusMeters);
            buf.writeFloat((float) pressure.deltaHpa);
        }
        int winds = Math.min(SyncedAtmosphere.MAX_WIND_SAMPLES, atmosphere.winds.size());
        buf.writeByte(winds);
        for (int i = 0; i < winds; i++) {
            SyncedAtmosphere.Wind wind = atmosphere.winds.get(i);
            buf.writeLong(wind.id);
            buf.writeDouble(wind.x);
            buf.writeDouble(wind.z);
            buf.writeDouble(wind.windXMps);
            buf.writeDouble(wind.windZMps);
        }
    }

    private static SyncedAtmosphere readAtmosphere(ByteBuf buf) {
        int frontCount = buf.readUnsignedByte();
        if (frontCount > SyncedAtmosphere.MAX_FRONTS) throw new IllegalArgumentException("too many synced fronts");
        List<SyncedAtmosphere.Front> fronts = new ArrayList<SyncedAtmosphere.Front>(frontCount);
        for (int i = 0; i < frontCount; i++) {
            fronts.add(
                new SyncedAtmosphere.Front(
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readBoolean()));
        }
        int poolCount = buf.readUnsignedByte();
        if (poolCount > SyncedAtmosphere.MAX_COLD_POOLS) throw new IllegalArgumentException("too many synced pools");
        List<SyncedAtmosphere.ColdPool> pools = new ArrayList<SyncedAtmosphere.ColdPool>(poolCount);
        for (int i = 0; i < poolCount; i++) {
            pools.add(
                new SyncedAtmosphere.ColdPool(
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat()));
        }
        int pressureCount = buf.readUnsignedByte();
        if (pressureCount > SyncedAtmosphere.MAX_PRESSURE_SYSTEMS) {
            throw new IllegalArgumentException("too many synced pressure systems");
        }
        List<SyncedAtmosphere.Pressure> pressures = new ArrayList<SyncedAtmosphere.Pressure>(pressureCount);
        for (int i = 0; i < pressureCount; i++) {
            pressures.add(
                new SyncedAtmosphere.Pressure(
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat()));
        }
        int windCount = buf.readUnsignedByte();
        if (windCount > SyncedAtmosphere.MAX_WIND_SAMPLES) {
            throw new IllegalArgumentException("too many synced wind samples");
        }
        List<SyncedAtmosphere.Wind> winds = new ArrayList<SyncedAtmosphere.Wind>(windCount);
        for (int i = 0; i < windCount; i++) {
            winds.add(
                new SyncedAtmosphere.Wind(
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble()));
        }
        return new SyncedAtmosphere(fronts, pools, pressures, winds);
    }

    private static <T> T readEnum(ByteBuf buf, T[] values) {
        int index = buf.readUnsignedByte();
        if (index >= values.length) throw new IllegalArgumentException("invalid enum ordinal: " + index);
        return values[index];
    }

    public static class Handler implements IMessageHandler<MessageWeatherSync, IMessage> {

        @Override
        public IMessage onMessage(MessageWeatherSync message, MessageContext ctx) {
            FuzziWeatherPlus.proxy.handleWeatherSync(message);
            return null;
        }
    }
}
