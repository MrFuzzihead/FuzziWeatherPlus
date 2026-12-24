package com.mrfuzzihead.fuzziweatherplus.network;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureState;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server-to-client exposure snapshot/clear sync. The payload is fixed-size and side-neutral so it can be
 * unit-tested without Minecraft.
 */
public class MessageExposureSync implements IMessage {

    public static final byte VERSION = 1;
    public static final byte CLEAR = 0;
    public static final byte SYNC = 1;

    public byte action;
    public int dimension;
    public int sequence;
    public float wetness01;
    public float chill01;
    public float effectiveTemperatureC;
    public float airTemperatureC;
    public float exposedWindMps;
    public float windBlock01;
    public float sunDry01;
    public float heatSource01;
    public float precipitationIntensity01;
    public ShelterClass shelterClass = ShelterClass.OPEN;
    public float movementPenalty01;
    public float miningPenalty01;
    public boolean effectsEnabled;
    public boolean localized;
    public boolean precipitating;

    public MessageExposureSync() {}

    public static MessageExposureSync clear(int dimension, int sequence) {
        MessageExposureSync message = new MessageExposureSync();
        message.action = CLEAR;
        message.dimension = dimension;
        message.sequence = sequence;
        return message;
    }

    public static MessageExposureSync snapshot(int dimension, int sequence, ExposureReading reading,
        boolean effectsEnabled, boolean localized, boolean precipitating) {
        ExposureReading source = reading == null ? ExposureReading.neutral(null) : reading;
        ExposureState state = source.getState();
        MessageExposureSync message = new MessageExposureSync();
        message.action = SYNC;
        message.dimension = dimension;
        message.sequence = sequence;
        message.wetness01 = (float) state.getWetness01();
        message.chill01 = (float) state.getChill01();
        message.effectiveTemperatureC = (float) source.getEffectiveTemperatureCelsius();
        message.airTemperatureC = (float) source.getAirTemperatureCelsius();
        message.exposedWindMps = (float) source.getExposedWindMps();
        message.windBlock01 = (float) source.getWindBlock01();
        message.sunDry01 = (float) source.getSunDry01();
        message.heatSource01 = (float) source.getHeatSource01();
        message.precipitationIntensity01 = (float) source.getPrecipitationIntensity01();
        message.shelterClass = source.getShelterClass() == null ? ShelterClass.OPEN : source.getShelterClass();
        message.movementPenalty01 = (float) source.getMovementPenalty01();
        message.miningPenalty01 = (float) source.getMiningPenalty01();
        message.effectsEnabled = effectsEnabled;
        message.localized = localized;
        message.precipitating = precipitating;
        return message;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int version = buf.readUnsignedByte();
        if (version != VERSION) {
            throw new IllegalArgumentException("unsupported exposure sync version: " + version);
        }
        int actionValue = buf.readUnsignedByte();
        if (actionValue != CLEAR && actionValue != SYNC) {
            throw new IllegalArgumentException("invalid exposure sync action: " + actionValue);
        }
        action = (byte) actionValue;
        dimension = buf.readInt();
        sequence = buf.readInt();
        wetness01 = sanitize01(buf.readFloat());
        chill01 = sanitize01(buf.readFloat());
        effectiveTemperatureC = sanitizeTemperature(buf.readFloat());
        airTemperatureC = sanitizeTemperature(buf.readFloat());
        exposedWindMps = sanitizeNonNegative(buf.readFloat());
        windBlock01 = sanitize01(buf.readFloat());
        sunDry01 = sanitize01(buf.readFloat());
        heatSource01 = sanitize01(buf.readFloat());
        precipitationIntensity01 = sanitize01(buf.readFloat());
        int shelterOrdinal = buf.readUnsignedByte();
        ShelterClass[] shelterValues = ShelterClass.values();
        if (shelterOrdinal >= shelterValues.length) {
            throw new IllegalArgumentException("invalid shelter class ordinal: " + shelterOrdinal);
        }
        shelterClass = shelterValues[shelterOrdinal];
        movementPenalty01 = sanitize01(buf.readFloat());
        miningPenalty01 = sanitize01(buf.readFloat());
        effectsEnabled = buf.readBoolean();
        localized = buf.readBoolean();
        precipitating = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        validateAction();
        if (shelterClass == null) {
            shelterClass = ShelterClass.OPEN;
        }
        buf.writeByte(VERSION);
        buf.writeByte(action);
        buf.writeInt(dimension);
        buf.writeInt(sequence);
        buf.writeFloat(sanitize01(wetness01));
        buf.writeFloat(sanitize01(chill01));
        buf.writeFloat(sanitizeTemperature(effectiveTemperatureC));
        buf.writeFloat(sanitizeTemperature(airTemperatureC));
        buf.writeFloat(sanitizeNonNegative(exposedWindMps));
        buf.writeFloat(sanitize01(windBlock01));
        buf.writeFloat(sanitize01(sunDry01));
        buf.writeFloat(sanitize01(heatSource01));
        buf.writeFloat(sanitize01(precipitationIntensity01));
        buf.writeByte(shelterClass.ordinal());
        buf.writeFloat(sanitize01(movementPenalty01));
        buf.writeFloat(sanitize01(miningPenalty01));
        buf.writeBoolean(effectsEnabled);
        buf.writeBoolean(localized);
        buf.writeBoolean(precipitating);
    }

    private void validateAction() {
        if (action != CLEAR && action != SYNC) {
            throw new IllegalArgumentException("invalid exposure sync action: " + action);
        }
    }

    private static float sanitize01(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value < 0.0F) {
            return 0.0F;
        }
        if (value > 1.0F) {
            return 1.0F;
        }
        return value;
    }

    private static float sanitizeNonNegative(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value < 0.0F) {
            return 0.0F;
        }
        return value;
    }

    private static float sanitizeTemperature(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return 0.0F;
        }
        return value;
    }

    public static class Handler implements IMessageHandler<MessageExposureSync, IMessage> {

        @Override
        public IMessage onMessage(MessageExposureSync message, MessageContext ctx) {
            FuzziWeatherPlus.proxy.handleExposureSync(message);
            return null;
        }
    }
}
