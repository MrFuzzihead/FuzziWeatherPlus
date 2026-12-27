package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable bounded grid-cell sync snapshot for M6.3f; maps missing cells to zero/default values. */
public final class SyncedGrid {

    public static final int MODE_FULL = 0;
    public static final int MODE_SPARSE = 1;
    public static final int MODE_DELTA = 2;
    public static final int MAX_CELLS = 1024;
    public static final int MAX_REMOVED = 1024;
    public static final int MAX_PAYLOAD_BYTES = 65536;
    public static final int CELL_BYTES = 72;

    public final int dimension;
    public final long sequence;
    public final int mode;
    public final double originX;
    public final double originZ;
    public final int widthCells;
    public final int heightCells;
    public final double cellSizeMeters;
    public final double centerX;
    public final double centerZ;
    public final double rangeMeters;
    public final double timeSeconds;
    public final boolean truncated;
    public final List<Cell> cells;
    public final int[] removedIndices;

    public SyncedGrid(int dimension, long sequence, int mode, double originX, double originZ, int widthCells,
        int heightCells, double cellSizeMeters, double centerX, double centerZ, double rangeMeters, double timeSeconds,
        boolean truncated, List<Cell> cells, int[] removedIndices) {
        this.dimension = dimension;
        this.sequence = Math.max(0L, sequence);
        this.mode = mode == MODE_SPARSE || mode == MODE_DELTA ? mode : MODE_FULL;
        this.originX = finite(originX);
        this.originZ = finite(originZ);
        this.widthCells = clampInt(widthCells, 0, 64);
        this.heightCells = clampInt(heightCells, 0, 64);
        this.cellSizeMeters = Math.max(0.0D, finite(cellSizeMeters));
        this.centerX = finite(centerX);
        this.centerZ = finite(centerZ);
        this.rangeMeters = Math.max(0.0D, finite(rangeMeters));
        this.timeSeconds = Math.max(0.0D, finite(timeSeconds));
        this.truncated = truncated;
        List<Cell> copy = new ArrayList<Cell>();
        if (cells != null) {
            for (Cell c : cells) {
                if (c == null) continue;
                copy.add(c);
                if (copy.size() >= MAX_CELLS) break;
            }
        }
        this.cells = Collections.unmodifiableList(copy);
        int removedCount = removedIndices == null ? 0 : Math.min(removedIndices.length, MAX_REMOVED);
        this.removedIndices = new int[removedCount];
        for (int i = 0; i < removedCount; i++) this.removedIndices[i] = removedIndices[i];
    }

    public static SyncedGrid empty(int dimension, long sequence, double originX, double originZ, int widthCells,
        int heightCells, double cellSizeMeters, double centerX, double centerZ, double rangeMeters, double time) {
        return new SyncedGrid(
            dimension,
            sequence,
            MODE_FULL,
            originX,
            originZ,
            widthCells,
            heightCells,
            cellSizeMeters,
            centerX,
            centerZ,
            rangeMeters,
            time,
            false,
            Collections.<Cell>emptyList(),
            new int[0]);
    }

    public Cell cellAt(int index) {
        for (Cell c : cells) if (c.index == index) return c;
        return null;
    }

    public int payloadBytesEstimate() {
        return 48 + cells.size() * CELL_BYTES + removedIndices.length * 4;
    }

    private static double finite(double v) {
        return Double.isFinite(v) ? v : 0.0D;
    }

    private static int clampInt(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    /** Immutable column cell payload; all values are finite and clamped. */
    public static final class Cell {

        public final int index;
        public final int surfaceTypeOrdinal;
        public final float temperatureC;
        public final float humidity01;
        public final float pressurePerturbHpa;
        public final float elevationMeters;
        public final float windXMps;
        public final float windZMps;
        public final float cloud01;
        public final float precipitationProxy01;
        public final float surfaceMoisture01;
        public final float reflectivityDbz;
        public final float precipitationEfficiency01;
        public final float snowDepthMeters;

        public Cell(int index, int surfaceTypeOrdinal, float temperatureC, float humidity01, float pressurePerturbHpa,
            float elevationMeters, float windXMps, float windZMps, float cloud01, float precipitationProxy01,
            float surfaceMoisture01, float reflectivityDbz, float precipitationEfficiency01, float snowDepthMeters) {
            this.index = index;
            this.surfaceTypeOrdinal = Math.max(0, Math.min(3, surfaceTypeOrdinal));
            this.temperatureC = finiteF(temperatureC);
            this.humidity01 = clamp01(humidity01);
            this.pressurePerturbHpa = clampF(pressurePerturbHpa, -500.0F, 500.0F);
            this.elevationMeters = clampF(elevationMeters, -2000.0F, 20000.0F);
            this.windXMps = clampF(windXMps, -200.0F, 200.0F);
            this.windZMps = clampF(windZMps, -200.0F, 200.0F);
            this.cloud01 = clamp01(cloud01);
            this.precipitationProxy01 = clamp01(precipitationProxy01);
            this.surfaceMoisture01 = clamp01(surfaceMoisture01);
            this.reflectivityDbz = clampF(reflectivityDbz, 0.0F, 100.0F);
            this.precipitationEfficiency01 = clamp01(precipitationEfficiency01);
            this.snowDepthMeters = clampF(snowDepthMeters, 0.0F, 100.0F);
        }

        public boolean isDefault() {
            return surfaceTypeOrdinal == 0 && temperatureC == 0.0F
                && humidity01 == 0.0F
                && pressurePerturbHpa == 0.0F
                && elevationMeters == 0.0F
                && windXMps == 0.0F
                && windZMps == 0.0F
                && cloud01 == 0.0F
                && precipitationProxy01 == 0.0F
                && surfaceMoisture01 == 0.0F
                && reflectivityDbz == 0.0F
                && precipitationEfficiency01 == 0.0F
                && snowDepthMeters == 0.0F;
        }

        public boolean equalsValues(Cell other) {
            return other != null && index == other.index
                && surfaceTypeOrdinal == other.surfaceTypeOrdinal
                && temperatureC == other.temperatureC
                && humidity01 == other.humidity01
                && pressurePerturbHpa == other.pressurePerturbHpa
                && elevationMeters == other.elevationMeters
                && windXMps == other.windXMps
                && windZMps == other.windZMps
                && cloud01 == other.cloud01
                && precipitationProxy01 == other.precipitationProxy01
                && surfaceMoisture01 == other.surfaceMoisture01
                && reflectivityDbz == other.reflectivityDbz
                && precipitationEfficiency01 == other.precipitationEfficiency01
                && snowDepthMeters == other.snowDepthMeters;
        }

        private static float finiteF(float v) {
            return Float.isNaN(v) || Float.isInfinite(v) ? 0.0F : v;
        }

        private static float clamp01(float v) {
            return clampF(v, 0.0F, 1.0F);
        }

        private static float clampF(float v, float min, float max) {
            v = finiteF(v);
            return v < min ? min : (v > max ? max : v);
        }
    }
}
