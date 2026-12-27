package com.mrfuzzihead.fuzziweatherplus.network;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedGrid;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Versioned side-neutral M6.3f full grid-cell sync packet. Bounded by SyncedGrid hard caps; incompatible/oversized
 * payloads are rejected rather than partially decoded. Disabled configs never emit this packet.
 */
public class MessageGridSync implements IMessage {

    public static final byte VERSION = 1;
    public static final byte CLEAR = 0;
    public static final byte SNAPSHOT = 1;
    public static final int MAX_CELLS = SyncedGrid.MAX_CELLS;
    public static final int MAX_REMOVED = SyncedGrid.MAX_REMOVED;
    public static final int MAX_PAYLOAD_BYTES = SyncedGrid.MAX_PAYLOAD_BYTES;

    public byte action;
    public int dimension;
    public SyncedGrid grid;

    public MessageGridSync() {}

    public MessageGridSync(byte action, int dimension, SyncedGrid grid) {
        this.action = action;
        this.dimension = dimension;
        this.grid = grid;
    }

    public static MessageGridSync clear(int dimension) {
        return new MessageGridSync(CLEAR, dimension, null);
    }

    public static MessageGridSync snapshot(int dimension, SyncedGrid grid) {
        if (grid == null) throw new IllegalArgumentException("grid must not be null");
        return new MessageGridSync(SNAPSHOT, dimension, grid);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int version = buf.readUnsignedByte();
        if (version != VERSION) throw new IllegalArgumentException("unsupported grid sync version: " + version);
        int actionValue = buf.readUnsignedByte();
        if (actionValue != CLEAR && actionValue != SNAPSHOT) {
            throw new IllegalArgumentException("invalid grid sync action: " + actionValue);
        }
        action = (byte) actionValue;
        dimension = buf.readInt();
        if (action == CLEAR) {
            grid = null;
            return;
        }
        long sequence = buf.readLong();
        int mode = buf.readUnsignedByte();
        if (mode != SyncedGrid.MODE_FULL && mode != SyncedGrid.MODE_SPARSE && mode != SyncedGrid.MODE_DELTA) {
            throw new IllegalArgumentException("invalid grid sync mode: " + mode);
        }
        double originX = buf.readDouble();
        double originZ = buf.readDouble();
        int width = buf.readUnsignedByte();
        int height = buf.readUnsignedByte();
        if (width > 64 || height > 64) throw new IllegalArgumentException("invalid grid topology in sync payload");
        double cellSize = buf.readDouble();
        double centerX = buf.readDouble();
        double centerZ = buf.readDouble();
        double range = buf.readDouble();
        double time = buf.readDouble();
        boolean truncated = buf.readBoolean();
        int cellCount = buf.readUnsignedShort();
        if (cellCount > MAX_CELLS) throw new IllegalArgumentException("too many synced grid cells: " + cellCount);
        if (cellCount * SyncedGrid.CELL_BYTES > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("grid sync payload exceeds byte cap");
        }
        List<SyncedGrid.Cell> cells = new ArrayList<SyncedGrid.Cell>(cellCount);
        for (int i = 0; i < cellCount; i++) {
            int index = buf.readInt();
            int surfaceType = buf.readUnsignedByte();
            float temp = buf.readFloat();
            float humidity = buf.readFloat();
            float pressure = buf.readFloat();
            float elevation = buf.readFloat();
            float windX = buf.readFloat();
            float windZ = buf.readFloat();
            float cloud = buf.readFloat();
            float precip = buf.readFloat();
            float moisture = buf.readFloat();
            float reflectivity = buf.readFloat();
            float precipEff = buf.readFloat();
            float snowDepth = buf.readFloat();
            cells.add(
                new SyncedGrid.Cell(
                    index,
                    surfaceType,
                    temp,
                    humidity,
                    pressure,
                    elevation,
                    windX,
                    windZ,
                    cloud,
                    precip,
                    moisture,
                    reflectivity,
                    precipEff,
                    snowDepth));
        }
        int removedCount = buf.readUnsignedShort();
        if (removedCount > MAX_REMOVED)
            throw new IllegalArgumentException("too many removed grid cells: " + removedCount);
        int[] removed = new int[removedCount];
        for (int i = 0; i < removedCount; i++) removed[i] = buf.readInt();
        grid = new SyncedGrid(
            dimension,
            sequence,
            mode,
            originX,
            originZ,
            width,
            height,
            cellSize,
            centerX,
            centerZ,
            range,
            time,
            truncated,
            cells,
            removed);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        if (action != CLEAR && action != SNAPSHOT) throw new IllegalArgumentException("invalid grid sync action");
        buf.writeByte(VERSION);
        buf.writeByte(action);
        buf.writeInt(dimension);
        if (action == CLEAR) return;
        if (grid == null) throw new IllegalArgumentException("grid must not be null");
        if (grid.cells.size() > MAX_CELLS) throw new IllegalArgumentException("too many synced grid cells");
        if (grid.removedIndices.length > MAX_REMOVED) throw new IllegalArgumentException("too many removed grid cells");
        if (grid.payloadBytesEstimate() > MAX_PAYLOAD_BYTES)
            throw new IllegalArgumentException("grid sync payload exceeds byte cap");
        buf.writeLong(grid.sequence);
        buf.writeByte(grid.mode);
        buf.writeDouble(grid.originX);
        buf.writeDouble(grid.originZ);
        buf.writeByte(grid.widthCells);
        buf.writeByte(grid.heightCells);
        buf.writeDouble(grid.cellSizeMeters);
        buf.writeDouble(grid.centerX);
        buf.writeDouble(grid.centerZ);
        buf.writeDouble(grid.rangeMeters);
        buf.writeDouble(grid.timeSeconds);
        buf.writeBoolean(grid.truncated);
        buf.writeShort(grid.cells.size());
        for (SyncedGrid.Cell cell : grid.cells) {
            buf.writeInt(cell.index);
            buf.writeByte(cell.surfaceTypeOrdinal);
            buf.writeFloat(cell.temperatureC);
            buf.writeFloat(cell.humidity01);
            buf.writeFloat(cell.pressurePerturbHpa);
            buf.writeFloat(cell.elevationMeters);
            buf.writeFloat(cell.windXMps);
            buf.writeFloat(cell.windZMps);
            buf.writeFloat(cell.cloud01);
            buf.writeFloat(cell.precipitationProxy01);
            buf.writeFloat(cell.surfaceMoisture01);
            buf.writeFloat(cell.reflectivityDbz);
            buf.writeFloat(cell.precipitationEfficiency01);
            buf.writeFloat(cell.snowDepthMeters);
        }
        buf.writeShort(grid.removedIndices.length);
        for (int index : grid.removedIndices) buf.writeInt(index);
    }

    public static class Handler implements IMessageHandler<MessageGridSync, IMessage> {

        @Override
        public IMessage onMessage(MessageGridSync message, MessageContext ctx) {
            FuzziWeatherPlus.proxy.handleGridSync(message);
            return null;
        }
    }
}
