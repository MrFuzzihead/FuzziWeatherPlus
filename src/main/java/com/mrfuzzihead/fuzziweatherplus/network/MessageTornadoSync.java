package com.mrfuzzihead.fuzziweatherplus.network;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server-to-client tornado snapshot/clear sync. The payload is fixed-size per tornado and side-neutral so it can
 * be unit-tested without Minecraft. Numeric sanitization is enforced by the {@link SyncedTornado} constructor.
 */
public class MessageTornadoSync implements IMessage {

    public static final byte VERSION = 2;
    public static final byte CLEAR = 0;
    public static final byte SNAPSHOT = 1;
    public static final int MAX_TORNADOS = 64;
    public static final int MAX_TORNADOES = MAX_TORNADOS;

    public byte action;
    public int dimension;
    public List<SyncedTornado> tornados = new ArrayList<SyncedTornado>();

    public MessageTornadoSync() {}

    public MessageTornadoSync(byte action, int dimension, List<SyncedTornado> tornados) {
        this.action = action;
        this.dimension = dimension;
        if (tornados != null) {
            for (SyncedTornado tornado : tornados) {
                if (tornado != null) this.tornados.add(tornado);
            }
        }
    }

    public static MessageTornadoSync clear(int dimension) {
        MessageTornadoSync message = new MessageTornadoSync();
        message.action = CLEAR;
        message.dimension = dimension;
        return message;
    }

    public static MessageTornadoSync snapshot(int dimension, List<SyncedTornado> tornados) {
        MessageTornadoSync message = new MessageTornadoSync();
        message.action = SNAPSHOT;
        message.dimension = dimension;
        if (tornados != null) {
            for (SyncedTornado tornado : tornados) {
                if (tornado != null) message.tornados.add(tornado);
            }
        }
        return message;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int version = buf.readUnsignedByte();
        if (version != 1 && version != VERSION) {
            throw new IllegalArgumentException("unsupported tornado sync version: " + version);
        }
        int actionValue = buf.readUnsignedByte();
        if (actionValue != CLEAR && actionValue != SNAPSHOT) {
            throw new IllegalArgumentException("invalid tornado sync action: " + actionValue);
        }
        action = (byte) actionValue;
        dimension = buf.readInt();
        int count = buf.readUnsignedByte();
        if (count > MAX_TORNADOS) {
            throw new IllegalArgumentException("too many synced tornados: " + count);
        }
        tornados = new ArrayList<SyncedTornado>(count);
        for (int i = 0; i < count; i++) {
            long id = buf.readLong();
            long parentStormId = buf.readLong();
            double x = buf.readDouble();
            double z = buf.readDouble();
            double velocityXMps = buf.readDouble();
            double velocityZMps = buf.readDouble();
            double ageSeconds = buf.readDouble();
            TornadoStage stage = readStage(buf);
            float strength01 = buf.readFloat();
            float radiusMeters = buf.readFloat();
            float heightMeters = buf.readFloat();
            float tiltX = buf.readFloat();
            float tiltZ = buf.readFloat();
            float condensation01 = buf.readFloat();
            float windMps = buf.readFloat();
            float peakWindMps = buf.readFloat();
            TornadoIntensity efProxy = readIntensity(buf);
            boolean simulated = buf.readBoolean();
            int cycleIndex = 1;
            float occlusion01 = 0.0F;
            float vortexCoreRadiusMeters = 0.0F;
            float debrisCloudRadiusMeters = 0.0F;
            if (version >= 2) {
                cycleIndex = buf.readUnsignedByte();
                occlusion01 = buf.readFloat();
                vortexCoreRadiusMeters = buf.readFloat();
                debrisCloudRadiusMeters = buf.readFloat();
            }
            tornados.add(
                new SyncedTornado(
                    id,
                    parentStormId,
                    x,
                    z,
                    velocityXMps,
                    velocityZMps,
                    ageSeconds,
                    stage,
                    strength01,
                    radiusMeters,
                    heightMeters,
                    tiltX,
                    tiltZ,
                    condensation01,
                    windMps,
                    peakWindMps,
                    efProxy,
                    simulated,
                    cycleIndex,
                    occlusion01,
                    vortexCoreRadiusMeters,
                    debrisCloudRadiusMeters));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        validateAction();
        buf.writeByte(VERSION);
        buf.writeByte(action);
        buf.writeInt(dimension);
        int count = Math.min(MAX_TORNADOS, tornados == null ? 0 : tornados.size());
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            SyncedTornado tornado = tornados.get(i);
            if (tornado == null) throw new IllegalArgumentException("tornado must not be null");
            buf.writeLong(tornado.id);
            buf.writeLong(tornado.parentStormId);
            buf.writeDouble(tornado.x);
            buf.writeDouble(tornado.z);
            buf.writeDouble(tornado.velocityXMps);
            buf.writeDouble(tornado.velocityZMps);
            buf.writeDouble(tornado.ageSeconds);
            buf.writeByte(tornado.stage.ordinal());
            buf.writeFloat(tornado.strength01);
            buf.writeFloat(tornado.radiusMeters);
            buf.writeFloat(tornado.heightMeters);
            buf.writeFloat(tornado.tiltX);
            buf.writeFloat(tornado.tiltZ);
            buf.writeFloat(tornado.condensation01);
            buf.writeFloat(tornado.windMps);
            buf.writeFloat(tornado.peakWindMps);
            buf.writeByte(tornado.efProxy.ordinal());
            buf.writeBoolean(tornado.simulated);
            buf.writeByte(Math.max(1, Math.min(64, tornado.cycleIndex)));
            buf.writeFloat(tornado.occlusion01);
            buf.writeFloat(tornado.vortexCoreRadiusMeters);
            buf.writeFloat(tornado.debrisCloudRadiusMeters);
        }
    }

    private void validateAction() {
        if (action != CLEAR && action != SNAPSHOT) {
            throw new IllegalArgumentException("invalid tornado sync action: " + action);
        }
    }

    private static TornadoStage readStage(ByteBuf buf) {
        int ordinal = buf.readUnsignedByte();
        if (ordinal >= TornadoStage.values().length) {
            throw new IllegalArgumentException("invalid enum ordinal: " + ordinal);
        }
        return TornadoStage.fromOrdinal(ordinal);
    }

    private static TornadoIntensity readIntensity(ByteBuf buf) {
        int ordinal = buf.readUnsignedByte();
        TornadoIntensity[] values = TornadoIntensity.values();
        if (ordinal >= values.length) {
            throw new IllegalArgumentException("invalid enum ordinal: " + ordinal);
        }
        return values[ordinal];
    }

    public static class Handler implements IMessageHandler<MessageTornadoSync, IMessage> {

        @Override
        public IMessage onMessage(MessageTornadoSync message, MessageContext ctx) {
            FuzziWeatherPlus.proxy.handleTornadoSync(message);
            return null;
        }
    }
}
