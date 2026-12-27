package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.network.MessageGridSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedGrid;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client-thread per-dimension bounded mirror for M6.3f full grid-cell sync. Stores at most SyncedGrid.MAX_CELLS cells,
 * rejects stale/mismatched delta sequences, clears on dimension change/clear/disconnect/unload and keeps no unbounded
 * history. No rendering/gameplay behavior depends on it; debug/HUD consumers read bounded summaries/cell lookup.
 */
@SideOnly(Side.CLIENT)
public final class ClientGridState {

    private static int dimension = Integer.MIN_VALUE;
    private static long sequence = -1L;
    private static int mode = SyncedGrid.MODE_FULL;
    private static double originX;
    private static double originZ;
    private static int widthCells;
    private static int heightCells;
    private static double cellSizeMeters;
    private static double centerX;
    private static double centerZ;
    private static double rangeMeters;
    private static double serverTimeSeconds;
    private static boolean truncated;
    private static final Map<Integer, SyncedGrid.Cell> CELLS = new LinkedHashMap<Integer, SyncedGrid.Cell>();
    private static long received;
    private static long cleared;
    private static long rejected;
    private static long lastSequenceAccepted = -1L;

    private ClientGridState() {}

    public static void handle(MessageGridSync message) {
        if (message == null) return;
        if (message.action == MessageGridSync.CLEAR) {
            int clearDim = message.dimension;
            if (dimension == Integer.MIN_VALUE || dimension == clearDim) {
                resetState();
                dimension = clearDim;
                sequence = 0L;
            }
            cleared++;
            return;
        }
        if (message.action != MessageGridSync.SNAPSHOT || message.grid == null) return;
        SyncedGrid grid = message.grid;
        if (dimension != grid.dimension) {
            resetState();
            dimension = grid.dimension;
            sequence = -1L;
        }
        boolean delta = grid.mode == SyncedGrid.MODE_DELTA;
        if (delta && (sequence < 0L || grid.sequence <= sequence)) {
            rejected++;
            return;
        }
        if (grid.sequence < sequence && !delta) {
            rejected++;
            return;
        }
        if (!delta) CELLS.clear();
        if (grid.removedIndices != null) {
            for (int index : grid.removedIndices) CELLS.remove(Integer.valueOf(index));
        }
        if (grid.cells != null) {
            for (SyncedGrid.Cell cell : grid.cells) {
                if (cell == null) continue;
                if (CELLS.size() >= SyncedGrid.MAX_CELLS && !CELLS.containsKey(Integer.valueOf(cell.index))) {
                    truncated = true;
                    continue;
                }
                CELLS.put(Integer.valueOf(cell.index), cell);
            }
        }
        sequence = grid.sequence;
        lastSequenceAccepted = grid.sequence;
        mode = grid.mode;
        originX = grid.originX;
        originZ = grid.originZ;
        widthCells = grid.widthCells;
        heightCells = grid.heightCells;
        cellSizeMeters = grid.cellSizeMeters;
        centerX = grid.centerX;
        centerZ = grid.centerZ;
        rangeMeters = grid.rangeMeters;
        serverTimeSeconds = grid.timeSeconds;
        truncated = truncated || grid.truncated;
        received++;
    }

    public static void clearAll() {
        resetState();
        dimension = Integer.MIN_VALUE;
        sequence = -1L;
        lastSequenceAccepted = -1L;
    }

    private static void resetState() {
        CELLS.clear();
        mode = SyncedGrid.MODE_FULL;
        originX = 0.0D;
        originZ = 0.0D;
        widthCells = 0;
        heightCells = 0;
        cellSizeMeters = 0.0D;
        centerX = 0.0D;
        centerZ = 0.0D;
        rangeMeters = 0.0D;
        serverTimeSeconds = 0.0D;
        truncated = false;
    }

    public static boolean hasGrid() {
        return !CELLS.isEmpty() || widthCells > 0;
    }

    public static int dimension() {
        return dimension;
    }

    public static long sequence() {
        return sequence;
    }

    public static int mode() {
        return mode;
    }

    public static int cellCount() {
        return CELLS.size();
    }

    public static int widthCells() {
        return widthCells;
    }

    public static int heightCells() {
        return heightCells;
    }

    public static double cellSizeMeters() {
        return cellSizeMeters;
    }

    public static double originX() {
        return originX;
    }

    public static double originZ() {
        return originZ;
    }

    public static double centerX() {
        return centerX;
    }

    public static double centerZ() {
        return centerZ;
    }

    public static double rangeMeters() {
        return rangeMeters;
    }

    public static boolean truncated() {
        return truncated;
    }

    public static long receivedCount() {
        return received;
    }

    public static long clearedCount() {
        return cleared;
    }

    public static long rejectedCount() {
        return rejected;
    }

    public static SyncedGrid.Cell cellAt(int index) {
        return CELLS.get(Integer.valueOf(index));
    }

    public static List<SyncedGrid.Cell> cells() {
        return Collections.unmodifiableList(new ArrayList<SyncedGrid.Cell>(CELLS.values()));
    }

    /** Nearest synced cell at world x/z, or null when out of bounds/not cached (callers fall back to summaries). */
    public static SyncedGrid.Cell cellAtWorld(double x, double z) {
        if (!hasGrid() || cellSizeMeters <= 0.0D) return null;
        int i = (int) Math.floor((x - originX) / cellSizeMeters);
        int j = (int) Math.floor((z - originZ) / cellSizeMeters);
        if (i < 0 || j < 0 || i >= widthCells || j >= heightCells) return null;
        return cellAt(j * widthCells + i);
    }

    public static String summary() {
        return String.format(
            Locale.ROOT,
            "gridSync dim=%d seq=%d mode=%d cells=%d/%dx%d received=%d cleared=%d rejected=%d truncated=%s range=%.0fm",
            dimension,
            sequence,
            mode,
            CELLS.size(),
            widthCells,
            heightCells,
            received,
            cleared,
            rejected,
            truncated,
            rangeMeters);
    }
}
