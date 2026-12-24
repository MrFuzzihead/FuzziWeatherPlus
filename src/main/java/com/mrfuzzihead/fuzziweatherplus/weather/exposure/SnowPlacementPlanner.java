package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Deterministic candidate column generator for snow accumulation and melt scans. */
public final class SnowPlacementPlanner {

    public static final int MIN_COUNT = 0;
    public static final int MAX_COUNT = 64;
    public static final int MIN_RADIUS = 0;
    public static final int MAX_RADIUS = 128;

    private static final long LCG_MULTIPLIER = 6364136223846793005L;
    private static final long LCG_INCREMENT = 1442695040888963407L;

    private SnowPlacementPlanner() {}

    public static final class Column {

        public final int x;
        public final int z;

        public Column(int x, int z) {
            this.x = x;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Column)) {
                return false;
            }
            Column column = (Column) other;
            return x == column.x && z == column.z;
        }

        @Override
        public int hashCode() {
            return 31 * x + z;
        }

        @Override
        public String toString() {
            return "Column{x=" + x + ", z=" + z + '}';
        }
    }

    public static List<Column> candidates(double centerX, double centerZ, int radiusBlocks, long seed, int count) {
        int clampedCount = Math.max(MIN_COUNT, Math.min(MAX_COUNT, count));
        if (clampedCount == 0) {
            return Collections.emptyList();
        }
        int radius = Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radiusBlocks));
        double cx = Double.isNaN(centerX) || Double.isInfinite(centerX) ? 0.0D : centerX;
        double cz = Double.isNaN(centerZ) || Double.isInfinite(centerZ) ? 0.0D : centerZ;
        int baseX = (int) Math.floor(cx);
        int baseZ = (int) Math.floor(cz);
        double radiusSq = (double) radius * (double) radius;

        long state = mixSeed(seed, baseX, baseZ);
        List<Column> result = new ArrayList<Column>(clampedCount);
        Set<Column> seen = new HashSet<Column>();
        int maxAttempts = clampedCount * 64 + 256;
        int attempts = 0;
        while (result.size() < clampedCount && attempts < maxAttempts) {
            attempts++;
            state = state * LCG_MULTIPLIER + LCG_INCREMENT;
            int dx = nextOffset(state, radius);
            state = state * LCG_MULTIPLIER + LCG_INCREMENT;
            int dz = nextOffset(state, radius);
            int x = baseX + dx;
            int z = baseZ + dz;
            if (!withinRadius(x, z, cx, cz, radiusSq)) {
                continue;
            }
            Column column = new Column(x, z);
            if (seen.add(column)) {
                result.add(column);
            }
        }

        if (result.size() < clampedCount) {
            for (int dz = -radius; dz <= radius && result.size() < clampedCount; dz++) {
                for (int dx = -radius; dx <= radius && result.size() < clampedCount; dx++) {
                    int x = baseX + dx;
                    int z = baseZ + dz;
                    if (!withinRadius(x, z, cx, cz, radiusSq)) {
                        continue;
                    }
                    Column column = new Column(x, z);
                    if (seen.add(column)) {
                        result.add(column);
                    }
                }
            }
        }
        return result;
    }

    private static long mixSeed(long seed, int baseX, int baseZ) {
        long mixed = seed ^ ((long) baseX * 0x9E3779B97F4A7C15L) ^ ((long) baseZ * 0xC2B2AE3D27D4EB4FL);
        mixed ^= mixed >>> 33;
        mixed *= 0xFF51AFD7ED558CCDL;
        mixed ^= mixed >>> 33;
        mixed *= 0xC4CEB9FE1A85EC53L;
        mixed ^= mixed >>> 33;
        return mixed;
    }

    private static int nextOffset(long state, int radius) {
        int span = radius * 2 + 1;
        int value = (int) ((state >>> 32) & 0x7FFFFFFFL);
        return value % span - radius;
    }

    private static boolean withinRadius(int x, int z, double cx, double cz, double radiusSq) {
        double dx = x - cx;
        double dz = z - cz;
        return dx * dx + dz * dz <= radiusSq;
    }
}
