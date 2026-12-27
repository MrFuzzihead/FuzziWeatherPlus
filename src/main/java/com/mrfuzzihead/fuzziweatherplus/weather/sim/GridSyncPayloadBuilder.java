package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig;

/**
 * Pure deterministic ROI/cap/mode payload builder for M6.3f full grid-cell sync. Selects cells inside the configured
 * range and payload caps, supports sparse/full initial snapshots and delta updates with removals, never exceeds hard
 * SyncedGrid caps and leaves previous state handling to the caller when disabled.
 */
public final class GridSyncPayloadBuilder {

    private GridSyncPayloadBuilder() {}

    public static SyncedGrid build(int dimension, long sequence, double originX, double originZ, int widthCells,
        int heightCells, double cellSizeMeters, List<SyncedGrid.Cell> allCells, double centerX, double centerZ,
        double timeSeconds, GridSyncConfig config, Map<Integer, SyncedGrid.Cell> previous) {
        GridSyncConfig cfg = config == null ? GridSyncConfig.defaults() : config;
        if (!cfg.enabled) {
            return SyncedGrid.empty(
                dimension,
                sequence,
                originX,
                originZ,
                widthCells,
                heightCells,
                cellSizeMeters,
                centerX,
                centerZ,
                cfg.rangeBlocks,
                timeSeconds);
        }
        int maxCells = cfg.maxCellsForPayload();
        double rangeSq = cfg.rangeBlocks * cfg.rangeBlocks;
        List<SyncedGrid.Cell> selected = new ArrayList<SyncedGrid.Cell>();
        boolean truncated = false;
        Map<Integer, SyncedGrid.Cell> currentMap = new LinkedHashMap<Integer, SyncedGrid.Cell>();
        if (allCells != null) {
            for (SyncedGrid.Cell cell : allCells) {
                if (cell == null || cell.index < 0 || cell.index >= widthCells * heightCells) continue;
                int i = cell.index % Math.max(1, widthCells);
                int j = cell.index / Math.max(1, widthCells);
                double wx = originX + (i + 0.5D) * cellSizeMeters;
                double wz = originZ + (j + 0.5D) * cellSizeMeters;
                double dx = wx - centerX;
                double dz = wz - centerZ;
                if (dx * dx + dz * dz > rangeSq) continue;
                if (selected.size() >= maxCells) {
                    truncated = true;
                    continue;
                }
                selected.add(cell);
                currentMap.put(Integer.valueOf(cell.index), cell);
            }
        }
        if (previous != null && cfg.deltaEnabled) {
            List<SyncedGrid.Cell> changed = new ArrayList<SyncedGrid.Cell>();
            for (SyncedGrid.Cell cell : selected) {
                SyncedGrid.Cell old = previous.get(Integer.valueOf(cell.index));
                if (old == null && cell.isDefault()) continue;
                if (old == null || !cell.equalsValues(old)) changed.add(cell);
            }
            List<Integer> removed = new ArrayList<Integer>();
            for (Integer oldIndex : previous.keySet()) {
                if (!currentMap.containsKey(oldIndex) && removed.size() < SyncedGrid.MAX_REMOVED) {
                    removed.add(oldIndex);
                }
            }
            int removedPayload = removed.size() * 4;
            int changedBudget = Math.max(0, cfg.maxPayloadBytes - 48 - removedPayload) / SyncedGrid.CELL_BYTES;
            if (changed.size() > changedBudget) {
                changed = new ArrayList<SyncedGrid.Cell>(changed.subList(0, changedBudget));
                truncated = true;
            }
            int[] removedArray = new int[removed.size()];
            for (int i = 0; i < removed.size(); i++) removedArray[i] = removed.get(i)
                .intValue();
            SyncedGrid delta = new SyncedGrid(
                dimension,
                sequence,
                SyncedGrid.MODE_DELTA,
                originX,
                originZ,
                widthCells,
                heightCells,
                cellSizeMeters,
                centerX,
                centerZ,
                cfg.rangeBlocks,
                timeSeconds,
                truncated,
                changed,
                removedArray);
            if (delta.payloadBytesEstimate() <= cfg.maxPayloadBytes) return delta;
        }
        List<SyncedGrid.Cell> payload = new ArrayList<SyncedGrid.Cell>();
        boolean sparse = cfg.sparseEnabled;
        for (SyncedGrid.Cell cell : selected) {
            if (sparse && cell.isDefault()) continue;
            payload.add(cell);
        }
        return new SyncedGrid(
            dimension,
            sequence,
            sparse ? SyncedGrid.MODE_SPARSE : SyncedGrid.MODE_FULL,
            originX,
            originZ,
            widthCells,
            heightCells,
            cellSizeMeters,
            centerX,
            centerZ,
            cfg.rangeBlocks,
            timeSeconds,
            truncated,
            payload,
            new int[0]);
    }
}
