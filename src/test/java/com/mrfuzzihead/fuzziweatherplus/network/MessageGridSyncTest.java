package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedGrid;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class MessageGridSyncTest {

    @Test
    public void roundTripsClearFullSparseAndDeltaPayloadsWithinCaps() {
        SyncedGrid.Cell c1 = new SyncedGrid.Cell(
            3,
            1,
            22.5F,
            0.7F,
            -2.0F,
            64.0F,
            3.5F,
            -1.5F,
            0.4F,
            0.2F,
            0.6F,
            18.0F,
            0.65F,
            0.05F);
        SyncedGrid.Cell c2 = new SyncedGrid.Cell(
            7,
            2,
            -4.0F,
            1.0F,
            0.0F,
            70.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            1.0F,
            0.0F,
            0.0F,
            0.0F);
        SyncedGrid grid = new SyncedGrid(
            0,
            12L,
            SyncedGrid.MODE_DELTA,
            -512.0D,
            -512.0D,
            8,
            8,
            128.0D,
            0.0D,
            0.0D,
            512.0D,
            42.0D,
            true,
            Arrays.asList(c1, c2),
            new int[] { 1, 2 });
        ByteBuf buf = Unpooled.buffer();
        MessageGridSync.snapshot(0, grid)
            .toBytes(buf);
        assertTrue(buf.readableBytes() < SyncedGrid.MAX_PAYLOAD_BYTES);
        MessageGridSync decoded = new MessageGridSync();
        decoded.fromBytes(buf);
        assertEquals(MessageGridSync.SNAPSHOT, decoded.action);
        assertEquals(0, decoded.dimension);
        assertEquals(12L, decoded.grid.sequence);
        assertEquals(SyncedGrid.MODE_DELTA, decoded.grid.mode);
        assertTrue(decoded.grid.truncated);
        assertEquals(2, decoded.grid.cells.size());
        assertEquals(22.5F, decoded.grid.cellAt(3).temperatureC, 0.0F);
        assertEquals(2, decoded.grid.removedIndices.length);

        ByteBuf clear = Unpooled.buffer();
        MessageGridSync.clear(-1)
            .toBytes(clear);
        MessageGridSync clearDecoded = new MessageGridSync();
        clearDecoded.fromBytes(clear);
        assertEquals(MessageGridSync.CLEAR, clearDecoded.action);
        assertEquals(-1, clearDecoded.dimension);
        assertTrue(clearDecoded.grid == null);
    }

    @Test
    public void rejectsInvalidVersionActionModeAndCaps() {
        ByteBuf badVersion = Unpooled.buffer();
        badVersion.writeByte(99);
        try {
            new MessageGridSync().fromBytes(badVersion);
            fail("expected bad version rejection");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("version"));
        }
        ByteBuf badMode = Unpooled.buffer();
        badMode.writeByte(MessageGridSync.VERSION);
        badMode.writeByte(MessageGridSync.SNAPSHOT);
        badMode.writeInt(0);
        badMode.writeLong(1L);
        badMode.writeByte(99);
        try {
            new MessageGridSync().fromBytes(badMode);
            fail("expected bad mode rejection");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("mode"));
        }
        ByteBuf oversized = Unpooled.buffer();
        SyncedGrid empty = SyncedGrid.empty(0, 1L, 0.0D, 0.0D, 8, 8, 128.0D, 0.0D, 0.0D, 512.0D, 0.0D);
        MessageGridSync.snapshot(0, empty)
            .toBytes(oversized);
        // Set cell count (after header) beyond hard cap.
        int countOffset = 1 + 1 + 4 + 8 + 1 + 8 + 8 + 1 + 1 + 8 + 8 + 8 + 8 + 8 + 1;
        oversized.setShort(countOffset, SyncedGrid.MAX_CELLS + 1);
        try {
            new MessageGridSync().fromBytes(oversized);
            fail("expected cell cap rejection");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("too many"));
        }
        assertTrue(MessageGridSync.snapshot(0, empty).grid.cells.isEmpty());
        assertTrue(MessageGridSync.MAX_PAYLOAD_BYTES <= SyncedGrid.MAX_PAYLOAD_BYTES);
    }
}
