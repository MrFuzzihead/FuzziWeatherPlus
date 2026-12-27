package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig;

public class GridSyncPayloadBuilderTest {

    private static GridSyncConfig config(boolean enabled, int maxColumns, boolean sparse, boolean delta) {
        return GridSyncConfig.builder()
            .enabled(enabled)
            .rangeBlocks(200.0D)
            .maxColumns(maxColumns)
            .maxPayloadBytes(32768)
            .sparseEnabled(sparse)
            .deltaEnabled(delta)
            .build();
    }

    private static SyncedGrid.Cell cell(int index, float temp, boolean isDefault) {
        if (isDefault) return new SyncedGrid.Cell(
            index,
            0,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0.0F);
        return new SyncedGrid.Cell(index, 1, temp, 0.5F, 0.0F, 64.0F, 2.0F, -1.0F, 0.2F, 0.3F, 0.4F, 5.0F, 0.6F, 0.1F);
    }

    private static List<SyncedGrid.Cell> cells() {
        List<SyncedGrid.Cell> list = new ArrayList<SyncedGrid.Cell>();
        // 4x4 grid cell 128m around origin: only indices 0,1,4,5 within 200m of (128,128).
        for (int i = 0; i < 16; i++) {
            boolean near = i == 0 || i == 1 || i == 4 || i == 5;
            list.add(cell(i, near ? 20.0F + i : 30.0F, i == 0 || !near));
        }
        return list;
    }

    @Test
    public void disabledBuilderReturnsEmptyNoOpPayload() {
        SyncedGrid g = GridSyncPayloadBuilder
            .build(0, 1L, 0.0D, 0.0D, 4, 4, 128.0D, cells(), 128.0D, 128.0D, 0.0D, config(false, 4, true, true), null);
        assertTrue(g.cells.isEmpty());
        assertFalse(g.truncated);
    }

    @Test
    public void builderAppliesRoiSparseCapsAndDeterministicDeltaWithRemovals() {
        SyncedGrid full = GridSyncPayloadBuilder
            .build(0, 1L, 0.0D, 0.0D, 4, 4, 128.0D, cells(), 128.0D, 128.0D, 10.0D, config(true, 10, true, true), null);
        assertEquals(SyncedGrid.MODE_SPARSE, full.mode);
        assertEquals(3, full.cells.size());
        assertTrue(full.cellAt(1) != null);
        assertTrue(full.cellAt(0) == null);
        for (SyncedGrid.Cell c : full.cells) assertTrue(c.index == 1 || c.index == 4 || c.index == 5);
        Map<Integer, SyncedGrid.Cell> prev = new LinkedHashMap<Integer, SyncedGrid.Cell>();
        for (SyncedGrid.Cell c : full.cells) prev.put(Integer.valueOf(c.index), c);
        // Change cell 1, make cell 4 default/removed? Cell 4 remains in ROI but changed value.
        List<SyncedGrid.Cell> changed = cells();
        changed.set(1, cell(1, 99.0F, false));
        changed.set(4, cell(4, 21.0F, false));
        SyncedGrid delta = GridSyncPayloadBuilder
            .build(0, 2L, 0.0D, 0.0D, 4, 4, 128.0D, changed, 128.0D, 128.0D, 20.0D, config(true, 10, true, true), prev);
        assertEquals(SyncedGrid.MODE_DELTA, delta.mode);
        assertTrue(delta.cellAt(1).temperatureC == 99.0F);
        assertEquals(2, delta.cells.size());
        // Move observer far away -> no ROI cells, delta reports removals for prior indices.
        SyncedGrid emptyRoi = GridSyncPayloadBuilder.build(
            0,
            3L,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            changed,
            5000.0D,
            5000.0D,
            30.0D,
            config(true, 10, true, true),
            prev);
        assertEquals(SyncedGrid.MODE_DELTA, emptyRoi.mode);
        assertTrue(emptyRoi.cells.isEmpty());
        assertTrue(emptyRoi.removedIndices.length >= 1);
        // Column cap truncates deterministically.
        SyncedGrid capped = GridSyncPayloadBuilder.build(
            0,
            4L,
            0.0D,
            0.0D,
            4,
            4,
            128.0D,
            cells(),
            128.0D,
            128.0D,
            40.0D,
            config(true, 2, false, false),
            null);
        assertEquals(SyncedGrid.MODE_FULL, capped.mode);
        assertTrue(capped.truncated);
        assertTrue(capped.cells.size() <= 2);
    }

    @Test
    public void maxCellsForPayloadLeavesHeaderRoomUnderExactPayloadCap() {
        GridSyncConfig max = GridSyncConfig.builder()
            .enabled(true)
            .maxColumns(1024)
            .maxPayloadBytes(65536)
            .build();
        assertTrue(max.maxCellsForPayload() * SyncedGrid.CELL_BYTES + 64 <= max.maxPayloadBytes);
        assertTrue(max.maxCellsForPayload() <= 1024);
    }
}
