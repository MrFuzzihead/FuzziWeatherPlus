package com.mrfuzzihead.fuzziweatherplus.network;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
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
    private static final int MAX_LIGHTNING = 16;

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
                    overshootingTop));
        }
        atmosphere = readAtmosphere(buf);
        int lightningCount = buf.readUnsignedByte();
        if (lightningCount > MAX_LIGHTNING) {
            throw new IllegalArgumentException("too many synced lightning strikes: " + lightningCount);
        }
        lightning = new ArrayList<SyncedLightning>(lightningCount);
        for (int i = 0; i < lightningCount; i++) {
            lightning.add(
                new SyncedLightning(
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble()));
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
