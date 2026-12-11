package com.mrfuzzihead.fuzziweatherplus.network;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Production-facing storm shape sync. Compact prototype codec with no interpolation metadata yet. */
public class MessageWeatherSync implements IMessage {

    public static final byte CLEAR = 0;
    public static final byte SNAPSHOT = 1;
    private static final int MAX_STORMS = 64;

    public byte action;
    public int dimension;
    public float coreFraction;
    public List<SyncedStorm> storms = new ArrayList<SyncedStorm>();

    public MessageWeatherSync() {}

    public MessageWeatherSync(byte action, int dimension, float coreFraction, List<SyncedStorm> storms) {
        this.action = action;
        this.dimension = dimension;
        this.coreFraction = coreFraction;
        this.storms = storms;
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
            PrecipitationType type = PrecipitationType.values()[buf.readUnsignedByte()];
            storms.add(new SyncedStorm(id, x, z, radius, intensity, type));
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
        }
    }

    public static class Handler implements IMessageHandler<MessageWeatherSync, IMessage> {

        @Override
        public IMessage onMessage(MessageWeatherSync message, MessageContext ctx) {
            FuzziWeatherPlus.proxy.handleWeatherSync(message);
            return null;
        }
    }
}
