package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Bounded in-memory telemetry for grid NBT persistence scale validation (M6.3f). Records the most recent and
 * high-water mark write/read timing and encoded array statistics without retaining snapshots or payloads.
 */
public final class GridPersistenceTelemetry {

    private static volatile long lastWriteNanos;
    private static volatile long lastReadNanos;
    private static volatile long maxWriteNanos;
    private static volatile long maxReadNanos;
    private static volatile long lastEncodedBytes;
    private static volatile long maxEncodedBytes;
    private static volatile int lastColumns;
    private static volatile int lastPoints;
    private static volatile int lastArrays;
    private static volatile int lastSparseArrays;
    private static volatile long totalWrites;
    private static volatile long totalReads;

    private GridPersistenceTelemetry() {}

    public static synchronized void recordGridWrite(long nanos, int columns, int points, int arrays, int sparseArrays,
        long encodedBytes) {
        long safeNanos = Math.max(0L, nanos);
        lastWriteNanos = safeNanos;
        if (safeNanos > maxWriteNanos) maxWriteNanos = safeNanos;
        lastColumns = Math.max(0, columns);
        lastPoints = Math.max(0, points);
        lastArrays = Math.max(0, arrays);
        lastSparseArrays = Math.max(0, sparseArrays);
        lastEncodedBytes = Math.max(0L, encodedBytes);
        if (lastEncodedBytes > maxEncodedBytes) maxEncodedBytes = lastEncodedBytes;
        totalWrites++;
    }

    public static synchronized void recordGridRead(long nanos, int columns, int points) {
        long safeNanos = Math.max(0L, nanos);
        lastReadNanos = safeNanos;
        if (safeNanos > maxReadNanos) maxReadNanos = safeNanos;
        lastColumns = Math.max(0, columns);
        lastPoints = Math.max(0, points);
        totalReads++;
    }

    public static synchronized void reset() {
        lastWriteNanos = 0L;
        lastReadNanos = 0L;
        maxWriteNanos = 0L;
        maxReadNanos = 0L;
        lastEncodedBytes = 0L;
        maxEncodedBytes = 0L;
        lastColumns = 0;
        lastPoints = 0;
        lastArrays = 0;
        lastSparseArrays = 0;
        totalWrites = 0L;
        totalReads = 0L;
    }

    public static long lastWriteNanos() {
        return lastWriteNanos;
    }

    public static long lastReadNanos() {
        return lastReadNanos;
    }

    public static long maxWriteNanos() {
        return maxWriteNanos;
    }

    public static long maxReadNanos() {
        return maxReadNanos;
    }

    public static long lastEncodedBytes() {
        return lastEncodedBytes;
    }

    public static long maxEncodedBytes() {
        return maxEncodedBytes;
    }

    public static int lastColumns() {
        return lastColumns;
    }

    public static int lastPoints() {
        return lastPoints;
    }

    public static int lastArrays() {
        return lastArrays;
    }

    public static int lastSparseArrays() {
        return lastSparseArrays;
    }

    public static long totalWrites() {
        return totalWrites;
    }

    public static long totalReads() {
        return totalReads;
    }
}
