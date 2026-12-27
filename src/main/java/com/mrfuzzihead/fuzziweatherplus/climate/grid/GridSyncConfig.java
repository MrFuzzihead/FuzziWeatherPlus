package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Opt-in bounded full grid-cell client sync tuning for M6.3f; disabled by default preserves legacy summaries only. */
public final class GridSyncConfig {

    public final boolean enabled;
    public final int intervalTicks;
    public final double rangeBlocks;
    public final int maxColumns;
    public final int maxPayloadBytes;
    public final boolean sparseEnabled;
    public final boolean deltaEnabled;

    private GridSyncConfig(Builder b) {
        this.enabled = b.enabled;
        this.intervalTicks = clampInt(b.intervalTicks, 10, 1200);
        this.rangeBlocks = clamp(finite(b.rangeBlocks, 512.0D), 64.0D, 8192.0D);
        this.maxColumns = clampInt(b.maxColumns, 1, 1024);
        this.maxPayloadBytes = clampInt(b.maxPayloadBytes, 1024, 65536);
        this.sparseEnabled = b.sparseEnabled;
        this.deltaEnabled = b.deltaEnabled;
    }

    public static GridSyncConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public int maxCellsForPayload() {
        return Math.max(1, Math.min(maxColumns, (maxPayloadBytes - 64) / 72));
    }

    private static double finite(double v, double fallback) {
        return Double.isFinite(v) ? v : fallback;
    }

    private static double clamp(double v, double min, double max) {
        if (!Double.isFinite(v)) return min;
        return v < min ? min : (v > max ? max : v);
    }

    private static int clampInt(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static final class Builder {

        private boolean enabled;
        private int intervalTicks = 20;
        private double rangeBlocks = 512.0D;
        private int maxColumns = 256;
        private int maxPayloadBytes = 32768;
        private boolean sparseEnabled = true;
        private boolean deltaEnabled = true;

        private Builder() {}

        public Builder enabled(boolean v) {
            this.enabled = v;
            return this;
        }

        public Builder intervalTicks(int v) {
            this.intervalTicks = v;
            return this;
        }

        public Builder rangeBlocks(double v) {
            this.rangeBlocks = v;
            return this;
        }

        public Builder maxColumns(int v) {
            this.maxColumns = v;
            return this;
        }

        public Builder maxPayloadBytes(int v) {
            this.maxPayloadBytes = v;
            return this;
        }

        public Builder sparseEnabled(boolean v) {
            this.sparseEnabled = v;
            return this;
        }

        public Builder deltaEnabled(boolean v) {
            this.deltaEnabled = v;
            return this;
        }

        public GridSyncConfig build() {
            return new GridSyncConfig(this);
        }
    }
}
