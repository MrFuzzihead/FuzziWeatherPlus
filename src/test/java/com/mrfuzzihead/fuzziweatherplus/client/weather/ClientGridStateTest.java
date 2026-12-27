package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageGridSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedGrid;

public class ClientGridStateTest {

    private static SyncedGrid.Cell cell(int idx, float temp) {
        return new SyncedGrid.Cell(idx, 1, temp, 0.5F, 0.0F, 64.0F, 1.0F, 2.0F, 0.1F, 0.2F, 0.3F, 4.0F, 0.5F, 0.0F);
    }

    @Test
    public void handlesFullDeltaDimensionSwitchClearAndStaleSequenceCleanup() {
        ClientGridState.clearAll();
        SyncedGrid full = new SyncedGrid(
            0,
            1L,
            SyncedGrid.MODE_FULL,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            0.0D,
            0.0D,
            512.0D,
            10.0D,
            false,
            Arrays.asList(cell(1, 20.0F), cell(2, 21.0F)),
            new int[0]);
        ClientGridState.handle(MessageGridSync.snapshot(0, full));
        assertEquals(0, ClientGridState.dimension());
        assertEquals(2, ClientGridState.cellCount());
        assertEquals(20.0F, ClientGridState.cellAtWorld(200.0D, 10.0D).temperatureC, 0.0F);

        SyncedGrid delta = new SyncedGrid(
            0,
            2L,
            SyncedGrid.MODE_DELTA,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            0.0D,
            0.0D,
            512.0D,
            20.0D,
            false,
            Collections.singletonList(cell(1, 99.0F)),
            new int[] { 2 });
        ClientGridState.handle(MessageGridSync.snapshot(0, delta));
        assertEquals(1, ClientGridState.cellCount());
        assertEquals(99.0F, ClientGridState.cellAt(1).temperatureC, 0.0F);
        // Stale sequence is rejected.
        long rejectedBefore = ClientGridState.rejectedCount();
        ClientGridState.handle(
            MessageGridSync.snapshot(
                0,
                new SyncedGrid(
                    0,
                    1L,
                    SyncedGrid.MODE_DELTA,
                    0.0D,
                    0.0D,
                    4,
                    4,
                    128.0D,
                    0.0D,
                    0.0D,
                    512.0D,
                    30.0D,
                    false,
                    Collections.singletonList(cell(1, 1.0F)),
                    new int[0])));
        assertEquals(rejectedBefore + 1L, ClientGridState.rejectedCount());
        assertEquals(99.0F, ClientGridState.cellAt(1).temperatureC, 0.0F);

        // Dimension change clears old state.
        SyncedGrid nether = new SyncedGrid(
            -1,
            1L,
            SyncedGrid.MODE_SPARSE,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            0.0D,
            0.0D,
            512.0D,
            40.0D,
            false,
            Collections.singletonList(cell(5, 50.0F)),
            new int[0]);
        ClientGridState.handle(MessageGridSync.snapshot(-1, nether));
        assertEquals(-1, ClientGridState.dimension());
        assertEquals(1, ClientGridState.cellCount());
        assertEquals(50.0F, ClientGridState.cellAt(5).temperatureC, 0.0F);

        ClientGridState.handle(MessageGridSync.clear(-1));
        assertEquals(0, ClientGridState.cellCount());
        assertTrue(
            ClientGridState.summary()
                .contains("gridSync"));
        ClientGridState.clearAll();
        assertTrue(!ClientGridState.hasGrid());
        assertEquals(Integer.MIN_VALUE, ClientGridState.dimension());
    }

    @Test
    public void firstDeltaWithoutBaselineIsRejectedThenFullRecovers() {
        ClientGridState.clearAll();
        SyncedGrid firstDelta = new SyncedGrid(
            0,
            4L,
            SyncedGrid.MODE_DELTA,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            0.0D,
            0.0D,
            512.0D,
            10.0D,
            false,
            Collections.singletonList(cell(1, 42.0F)),
            new int[0]);
        long rejected = ClientGridState.rejectedCount();
        ClientGridState.handle(MessageGridSync.snapshot(0, firstDelta));
        assertEquals(rejected + 1L, ClientGridState.rejectedCount());
        assertTrue(!ClientGridState.hasGrid());
        SyncedGrid recovery = new SyncedGrid(
            0,
            5L,
            SyncedGrid.MODE_FULL,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            0.0D,
            0.0D,
            512.0D,
            20.0D,
            false,
            Collections.singletonList(cell(1, 43.0F)),
            new int[0]);
        ClientGridState.handle(MessageGridSync.snapshot(0, recovery));
        assertEquals(43.0F, ClientGridState.cellAt(1).temperatureC, 0.0F);
        ClientGridState.clearAll();
    }
}
