package com.mrfuzzihead.fuzziweatherplus.network;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Versioned server-to-client sync for the active observed warnings and hazards produced by M6.2f. The payload is
 * side-neutral and bounded so it can be unit-tested without Minecraft. Numeric sanitization is enforced by the
 * {@link WarningAlert} and {@link ObservedHazard} constructors; the wire format additionally rejects oversized
 * counts, polygon point lists, summaries, invalid enum ordinals and unknown versions/actions.
 */
public class MessageWarningSync implements IMessage {

    public static final byte VERSION = 1;
    public static final byte CLEAR = 0;
    public static final byte SNAPSHOT = 1;
    public static final int MAX_WARNINGS = 32;
    public static final int MAX_HAZARDS = 32;
    public static final int MAX_POLYGON_POINTS = 16;
    public static final int MAX_SUMMARY_LENGTH = 256;

    public byte action;
    public int dimension;
    public double serverTimeSeconds;
    public List<WarningAlert> warnings = new ArrayList<WarningAlert>();
    public List<ObservedHazard> hazards = new ArrayList<ObservedHazard>();

    public MessageWarningSync() {}

    public MessageWarningSync(byte action, int dimension, double serverTimeSeconds, List<WarningAlert> warnings,
        List<ObservedHazard> hazards) {
        this.action = action;
        this.dimension = dimension;
        this.serverTimeSeconds = sanitizeNonNegative(serverTimeSeconds);
        if (warnings != null) {
            for (WarningAlert warning : warnings) {
                if (warning != null) this.warnings.add(warning);
            }
        }
        if (hazards != null) {
            for (ObservedHazard hazard : hazards) {
                if (hazard != null) this.hazards.add(hazard);
            }
        }
    }

    public static MessageWarningSync snapshot(int dimension, double serverTimeSeconds, List<WarningAlert> warnings,
        List<ObservedHazard> hazards) {
        return new MessageWarningSync(SNAPSHOT, dimension, serverTimeSeconds, warnings, hazards);
    }

    public static MessageWarningSync clear(int dimension) {
        return new MessageWarningSync(CLEAR, dimension, 0.0D, null, null);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int version = buf.readUnsignedByte();
        if (version != VERSION) {
            throw new IllegalArgumentException("unsupported warning sync version: " + version);
        }
        int actionValue = buf.readUnsignedByte();
        if (actionValue != CLEAR && actionValue != SNAPSHOT) {
            throw new IllegalArgumentException("invalid warning sync action: " + actionValue);
        }
        action = (byte) actionValue;
        dimension = buf.readInt();
        double decodedServerTime = sanitizeNonNegative(buf.readDouble());

        int warningCount = buf.readUnsignedByte();
        if (warningCount > MAX_WARNINGS) {
            throw new IllegalArgumentException("too many synced warnings: " + warningCount);
        }
        if (action == CLEAR && warningCount > 0) {
            throw new IllegalArgumentException("clear warning sync must not carry warnings");
        }
        List<WarningAlert> decodedWarnings = new ArrayList<WarningAlert>(warningCount);
        for (int i = 0; i < warningCount; i++) {
            long id = buf.readLong();
            HazardType type = readEnum(buf, HazardType.values());
            HazardSeverity severity = readEnum(buf, HazardSeverity.values());
            WarningState state = readEnum(buf, WarningState.values());
            boolean active = buf.readBoolean();
            double confidence01 = buf.readDouble();
            double centerX = buf.readDouble();
            double centerZ = buf.readDouble();
            double radiusMeters = buf.readDouble();
            double issuedAtSeconds = buf.readDouble();
            double updatedAtSeconds = buf.readDouble();
            double expiresAtSeconds = buf.readDouble();
            long sourceHazardId = buf.readLong();
            long sourceStormId = buf.readLong();
            long sourceTornadoId = buf.readLong();
            int transitions = buf.readInt();
            int polygonCount = buf.readUnsignedByte();
            if (polygonCount > MAX_POLYGON_POINTS) {
                throw new IllegalArgumentException("too many warning polygon points: " + polygonCount);
            }
            double[] polygonX = new double[polygonCount];
            double[] polygonZ = new double[polygonCount];
            for (int point = 0; point < polygonCount; point++) {
                polygonX[point] = buf.readDouble();
                polygonZ[point] = buf.readDouble();
            }
            String summary = readSummary(buf);
            decodedWarnings.add(
                new WarningAlert(
                    id,
                    type,
                    severity,
                    state,
                    confidence01,
                    centerX,
                    centerZ,
                    radiusMeters,
                    polygonX,
                    polygonZ,
                    issuedAtSeconds,
                    updatedAtSeconds,
                    expiresAtSeconds,
                    active,
                    sourceHazardId,
                    sourceStormId,
                    sourceTornadoId,
                    transitions,
                    summary));
        }

        int hazardCount = buf.readUnsignedByte();
        if (hazardCount > MAX_HAZARDS) {
            throw new IllegalArgumentException("too many synced hazards: " + hazardCount);
        }
        if (action == CLEAR && hazardCount > 0) {
            throw new IllegalArgumentException("clear warning sync must not carry hazards");
        }
        List<ObservedHazard> decodedHazards = new ArrayList<ObservedHazard>(hazardCount);
        for (int i = 0; i < hazardCount; i++) {
            long id = buf.readLong();
            HazardType type = readEnum(buf, HazardType.values());
            HazardSeverity severity = readEnum(buf, HazardSeverity.values());
            boolean active = buf.readBoolean();
            double intensity01 = buf.readDouble();
            double centerX = buf.readDouble();
            double centerZ = buf.readDouble();
            double startX = buf.readDouble();
            double startZ = buf.readDouble();
            double endX = buf.readDouble();
            double endZ = buf.readDouble();
            double radiusMeters = buf.readDouble();
            double lengthMeters = buf.readDouble();
            double headingDegrees = buf.readDouble();
            double observedAtSeconds = buf.readDouble();
            double lastObservedAtSeconds = buf.readDouble();
            double expiresAtSeconds = buf.readDouble();
            long sourceStormId = buf.readLong();
            long sourceTornadoId = buf.readLong();
            decodedHazards.add(
                new ObservedHazard(
                    id,
                    type,
                    severity,
                    intensity01,
                    centerX,
                    centerZ,
                    startX,
                    startZ,
                    endX,
                    endZ,
                    radiusMeters,
                    lengthMeters,
                    headingDegrees,
                    observedAtSeconds,
                    lastObservedAtSeconds,
                    expiresAtSeconds,
                    active,
                    sourceStormId,
                    sourceTornadoId));
        }

        serverTimeSeconds = action == CLEAR ? 0.0D : decodedServerTime;
        warnings = decodedWarnings;
        hazards = decodedHazards;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        validateAction();
        boolean clear = action == CLEAR;
        buf.writeByte(VERSION);
        buf.writeByte(action);
        buf.writeInt(dimension);
        buf.writeDouble(clear ? 0.0D : sanitizeNonNegative(serverTimeSeconds));

        int warningCount = clear || warnings == null ? 0 : Math.min(MAX_WARNINGS, warnings.size());
        buf.writeByte(warningCount);
        for (int i = 0; i < warningCount; i++) {
            WarningAlert warning = warnings.get(i);
            if (warning == null) throw new IllegalArgumentException("warning must not be null");
            writeWarning(buf, warning);
        }

        int hazardCount = clear || hazards == null ? 0 : Math.min(MAX_HAZARDS, hazards.size());
        buf.writeByte(hazardCount);
        for (int i = 0; i < hazardCount; i++) {
            ObservedHazard hazard = hazards.get(i);
            if (hazard == null) throw new IllegalArgumentException("hazard must not be null");
            writeHazard(buf, hazard);
        }
    }

    private static void writeWarning(ByteBuf buf, WarningAlert warning) {
        buf.writeLong(warning.id);
        buf.writeByte(warning.type.ordinal());
        buf.writeByte(warning.severity.ordinal());
        buf.writeByte(warning.state.ordinal());
        buf.writeBoolean(warning.active);
        buf.writeDouble(warning.confidence01);
        buf.writeDouble(warning.centerX);
        buf.writeDouble(warning.centerZ);
        buf.writeDouble(warning.radiusMeters);
        buf.writeDouble(warning.issuedAtSeconds);
        buf.writeDouble(warning.updatedAtSeconds);
        buf.writeDouble(warning.expiresAtSeconds);
        buf.writeLong(warning.sourceHazardId);
        buf.writeLong(warning.sourceStormId);
        buf.writeLong(warning.sourceTornadoId);
        buf.writeInt(warning.transitions);
        int polygonCount = Math
            .min(MAX_POLYGON_POINTS, Math.min(arrayLength(warning.polygonX), arrayLength(warning.polygonZ)));
        buf.writeByte(polygonCount);
        for (int point = 0; point < polygonCount; point++) {
            buf.writeDouble(warning.polygonX[point]);
            buf.writeDouble(warning.polygonZ[point]);
        }
        String summary = truncateUtf8(warning.summary, MAX_SUMMARY_LENGTH);
        byte[] summaryBytes = summary.getBytes(StandardCharsets.UTF_8);
        buf.writeShort(summaryBytes.length);
        buf.writeBytes(summaryBytes);
    }

    private static void writeHazard(ByteBuf buf, ObservedHazard hazard) {
        buf.writeLong(hazard.id);
        buf.writeByte(hazard.type.ordinal());
        buf.writeByte(hazard.severity.ordinal());
        buf.writeBoolean(hazard.active);
        buf.writeDouble(hazard.intensity01);
        buf.writeDouble(hazard.centerX);
        buf.writeDouble(hazard.centerZ);
        buf.writeDouble(hazard.startX);
        buf.writeDouble(hazard.startZ);
        buf.writeDouble(hazard.endX);
        buf.writeDouble(hazard.endZ);
        buf.writeDouble(hazard.radiusMeters);
        buf.writeDouble(hazard.lengthMeters);
        buf.writeDouble(hazard.headingDegrees);
        buf.writeDouble(hazard.observedAtSeconds);
        buf.writeDouble(hazard.lastObservedAtSeconds);
        buf.writeDouble(hazard.expiresAtSeconds);
        buf.writeLong(hazard.sourceStormId);
        buf.writeLong(hazard.sourceTornadoId);
    }

    private static String readSummary(ByteBuf buf) {
        int length = buf.readUnsignedShort();
        if (length > MAX_SUMMARY_LENGTH) {
            throw new IllegalArgumentException("warning summary too long: " + length);
        }
        if (length > buf.readableBytes()) {
            throw new IllegalArgumentException("truncated warning summary: " + length);
        }
        if (length == 0) return "";
        byte[] bytes = new byte[length];
        buf.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private void validateAction() {
        if (action != CLEAR && action != SNAPSHOT) {
            throw new IllegalArgumentException("invalid warning sync action: " + action);
        }
    }

    private static <T> T readEnum(ByteBuf buf, T[] values) {
        int ordinal = buf.readUnsignedByte();
        if (ordinal >= values.length) {
            throw new IllegalArgumentException("invalid enum ordinal: " + ordinal);
        }
        return values[ordinal];
    }

    private static int arrayLength(double[] values) {
        return values == null ? 0 : values.length;
    }

    private static double sanitizeNonNegative(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0.0D) {
            return 0.0D;
        }
        return value;
    }

    /** Truncates a string so its UTF-8 encoding fits within {@code maxBytes} without splitting a code point. */
    private static String truncateUtf8(String value, int maxBytes) {
        if (value == null || value.isEmpty()) return "";
        byte[] full = value.getBytes(StandardCharsets.UTF_8);
        if (full.length <= maxBytes) return value;
        StringBuilder out = new StringBuilder(Math.min(value.length(), maxBytes));
        int used = 0;
        for (int index = 0; index < value.length();) {
            int codePoint = value.codePointAt(index);
            int charCount = Character.charCount(codePoint);
            String chunk = value.substring(index, index + charCount);
            int chunkBytes = chunk.getBytes(StandardCharsets.UTF_8).length;
            if (used + chunkBytes > maxBytes) break;
            out.append(chunk);
            used += chunkBytes;
            index += charCount;
        }
        return out.toString();
    }

    public static class Handler implements IMessageHandler<MessageWarningSync, IMessage> {

        @Override
        public IMessage onMessage(MessageWarningSync message, MessageContext ctx) {
            FuzziWeatherPlus.proxy.handleWarningSync(message);
            return null;
        }
    }
}
