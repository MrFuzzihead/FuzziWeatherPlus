package com.mrfuzzihead.fuzziweatherplus.network;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Debug localized-weather blob sync. This is a development-only packet; the production weather system will use
 * typed snapshots with versioning and delta compression.
 *
 * <p>
 * The codec is deliberately plain and side-neutral so it can be unit-tested without Minecraft. The client
 * handler is applied through the proxy, keeping client classes out of this common class.
 * </p>
 */
public class MessageDebugWeather implements IMessage {

    public static final byte CLEAR = 0;
    public static final byte ADD = 1;

    public byte action;
    public int dimension;
    public double x;
    public double z;
    public double radius;
    public float intensity;
    public boolean forceGlobal;
    public boolean thunder;

    public MessageDebugWeather() {}

    public MessageDebugWeather(byte action, int dimension, double x, double z, double radius, float intensity,
        boolean forceGlobal, boolean thunder) {
        this.action = action;
        this.dimension = dimension;
        this.x = x;
        this.z = z;
        this.radius = radius;
        this.intensity = intensity;
        this.forceGlobal = forceGlobal;
        this.thunder = thunder;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.action = buf.readByte();
        this.dimension = buf.readInt();
        this.x = buf.readDouble();
        this.z = buf.readDouble();
        this.radius = buf.readDouble();
        this.intensity = buf.readFloat();
        this.forceGlobal = buf.readBoolean();
        this.thunder = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(this.action);
        buf.writeInt(this.dimension);
        buf.writeDouble(this.x);
        buf.writeDouble(this.z);
        buf.writeDouble(this.radius);
        buf.writeFloat(this.intensity);
        buf.writeBoolean(this.forceGlobal);
        buf.writeBoolean(this.thunder);
    }

    public static class Handler implements IMessageHandler<MessageDebugWeather, IMessage> {

        @Override
        public IMessage onMessage(MessageDebugWeather message, MessageContext ctx) {
            // Client-bound only; the proxy schedules this onto the client thread and no-ops on the server.
            FuzziWeatherPlus.proxy.handleDebugWeather(message);
            return null;
        }
    }
}
