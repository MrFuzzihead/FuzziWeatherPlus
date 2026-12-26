package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.Arrays;

/**
 * Immutable observed-hazard warning/alert. Geometry is a bounded center/radius plus a convex polygon footprint.
 * Warnings are issued only from observed/current hazards; there are no future tornado genesis/path/ETA/EF fields.
 */
public final class WarningAlert {

    public final long id;
    public final HazardType type;
    public final HazardSeverity severity;
    public final WarningState state;
    public final double confidence01;
    public final double centerX;
    public final double centerZ;
    public final double radiusMeters;
    public final double[] polygonX;
    public final double[] polygonZ;
    public final double issuedAtSeconds;
    public final double updatedAtSeconds;
    public final double expiresAtSeconds;
    public final boolean active;
    public final long sourceHazardId;
    public final long sourceStormId;
    public final long sourceTornadoId;
    public final int transitions;
    public final String summary;

    public WarningAlert(long id, HazardType type, HazardSeverity severity, WarningState state, double confidence01,
        double centerX, double centerZ, double radiusMeters, double[] polygonX, double[] polygonZ,
        double issuedAtSeconds, double updatedAtSeconds, double expiresAtSeconds, boolean active, long sourceHazardId,
        long sourceStormId, long sourceTornadoId, int transitions, String summary) {
        this.id = Math.max(0L, id);
        this.type = type == null ? HazardType.DOWNBURST_WIND : type;
        this.severity = severity == null ? HazardSeverity.NONE : severity;
        this.state = state == null ? WarningState.ISSUED : state;
        this.confidence01 = ObservedHazard.clamp01(confidence01);
        this.centerX = ObservedHazard.finiteOrZero(centerX);
        this.centerZ = ObservedHazard.finiteOrZero(centerZ);
        this.radiusMeters = Math.max(0.0D, ObservedHazard.finiteOrZero(radiusMeters));
        double[] safePolygonX = sanitizePolygon(polygonX, this.centerX, this.centerZ, this.radiusMeters, true);
        double[] safePolygonZ = sanitizePolygon(polygonZ, this.centerZ, this.centerX, this.radiusMeters, false);
        if (safePolygonX.length != safePolygonZ.length) {
            int count = Math.min(safePolygonX.length, safePolygonZ.length);
            safePolygonX = Arrays.copyOf(safePolygonX, count);
            safePolygonZ = Arrays.copyOf(safePolygonZ, count);
        }
        this.polygonX = safePolygonX;
        this.polygonZ = safePolygonZ;
        this.issuedAtSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(issuedAtSeconds));
        this.updatedAtSeconds = Math.max(this.issuedAtSeconds, ObservedHazard.finiteOrZero(updatedAtSeconds));
        this.expiresAtSeconds = Math.max(this.updatedAtSeconds, ObservedHazard.finiteOrZero(expiresAtSeconds));
        this.active = active;
        this.sourceHazardId = sourceHazardId;
        this.sourceStormId = sourceStormId;
        this.sourceTornadoId = sourceTornadoId;
        this.transitions = Math.max(0, transitions);
        this.summary = summary == null ? "" : summary;
    }

    public boolean isActiveAt(double timeSeconds) {
        return active && state != WarningState.EXPIRED && ObservedHazard.finiteOrZero(timeSeconds) <= expiresAtSeconds;
    }

    public boolean coversPoint(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) return false;
        if (Math.hypot(x - centerX, z - centerZ) <= radiusMeters + 1.0E-9D) return true;
        return pointInPolygon(polygonX, polygonZ, x, z);
    }

    public boolean intersectsHazard(ObservedHazard hazard) {
        if (hazard == null) return false;
        if (hazard.type != type) return false;
        if (hazard.sourceStormId >= 0 && sourceStormId >= 0 && hazard.sourceStormId != sourceStormId) return false;
        if (hazard.sourceTornadoId >= 0 && sourceTornadoId >= 0 && hazard.sourceTornadoId != sourceTornadoId) {
            return false;
        }
        return Math.hypot(hazard.centerX - centerX, hazard.centerZ - centerZ)
            <= radiusMeters + hazard.radiusMeters + 1.0E-9D || coversPoint(hazard.centerX, hazard.centerZ);
    }

    private static double[] sanitizePolygon(double[] source, double centerA, double centerB, double radius,
        boolean primary) {
        if (source == null || source.length < 3) {
            double half = Math.max(10.0D, radius);
            return primary ? new double[] { centerA - half, centerA + half, centerA + half, centerA - half }
                : new double[] { centerB - half, centerB - half, centerB + half, centerB + half };
        }
        double[] copy = new double[source.length];
        for (int i = 0; i < source.length; i++) {
            double value = source[i];
            copy[i] = Double.isFinite(value) ? value : (primary ? centerA : centerB);
        }
        return copy;
    }

    private static boolean pointInPolygon(double[] xs, double[] zs, double x, double z) {
        if (xs == null || zs == null || xs.length < 3 || xs.length != zs.length) return false;
        boolean inside = false;
        int count = xs.length;
        for (int i = 0, j = count - 1; i < count; j = i++) {
            boolean intersect = ((zs[i] > z) != (zs[j] > z))
                && (x < (xs[j] - xs[i]) * (z - zs[i]) / (zs[j] - zs[i]) + xs[i]);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    public static final class Polygon {

        public final double[] x;
        public final double[] z;

        public Polygon(double[] x, double[] z) {
            this.x = x == null ? null : x.clone();
            this.z = z == null ? null : z.clone();
        }
    }
}
