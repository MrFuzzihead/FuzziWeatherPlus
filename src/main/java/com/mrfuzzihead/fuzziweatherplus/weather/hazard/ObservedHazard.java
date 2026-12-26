package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Immutable observed/current hazard footprint or swath. Swaths use a segment from {@code start} to {@code end} with
 * half-width {@code radiusMeters}; circular footprints have {@code start == end == center}. All values are finite and
 * bounded by {@link HazardMonitor} and its config. No future prediction fields exist here.
 */
public final class ObservedHazard {

    public final long id;
    public final HazardType type;
    public final HazardSeverity severity;
    public final double intensity01;
    public final double centerX;
    public final double centerZ;
    public final double startX;
    public final double startZ;
    public final double endX;
    public final double endZ;
    public final double radiusMeters;
    public final double lengthMeters;
    public final double headingDegrees;
    public final double observedAtSeconds;
    public final double lastObservedAtSeconds;
    public final double expiresAtSeconds;
    public final boolean active;
    public final long sourceStormId;
    public final long sourceTornadoId;

    public ObservedHazard(long id, HazardType type, HazardSeverity severity, double intensity01, double centerX,
        double centerZ, double startX, double startZ, double endX, double endZ, double radiusMeters,
        double lengthMeters, double headingDegrees, double observedAtSeconds, double lastObservedAtSeconds,
        double expiresAtSeconds, boolean active, long sourceStormId, long sourceTornadoId) {
        this.id = Math.max(0L, id);
        this.type = type == null ? HazardType.DOWNBURST_WIND : type;
        this.severity = severity == null ? HazardSeverity.NONE : severity;
        this.intensity01 = clamp01(intensity01);
        this.centerX = finiteOrZero(centerX);
        this.centerZ = finiteOrZero(centerZ);
        this.startX = finiteOrZero(startX);
        this.startZ = finiteOrZero(startZ);
        this.endX = finiteOrZero(endX);
        this.endZ = finiteOrZero(endZ);
        this.radiusMeters = Math.max(0.0D, finiteOrZero(radiusMeters));
        this.lengthMeters = Math.max(0.0D, finiteOrZero(lengthMeters));
        this.headingDegrees = normalizeHeading(headingDegrees);
        this.observedAtSeconds = Math.max(0.0D, finiteOrZero(observedAtSeconds));
        this.lastObservedAtSeconds = Math.max(this.observedAtSeconds, finiteOrZero(lastObservedAtSeconds));
        this.expiresAtSeconds = Math.max(this.lastObservedAtSeconds, finiteOrZero(expiresAtSeconds));
        this.active = active;
        this.sourceStormId = sourceStormId;
        this.sourceTornadoId = sourceTornadoId;
    }

    public boolean isActiveAt(double timeSeconds) {
        return active && finiteOrZero(timeSeconds) <= expiresAtSeconds;
    }

    /** True when the point is inside the circular footprint or swath segment capsule. */
    public boolean contains(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) return false;
        return distanceToSegment(x, z, startX, startZ, endX, endZ) <= radiusMeters + 1.0E-9D;
    }

    /** True when a circle around (x,z) with the supplied radius overlaps this footprint. */
    public boolean intersectsCircle(double x, double z, double radius) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) return false;
        double safeRadius = Math.max(0.0D, finiteOrZero(radius));
        return distanceToSegment(x, z, startX, startZ, endX, endZ) <= radiusMeters + safeRadius + 1.0E-9D;
    }

    public ObservedHazard withActive(boolean nextActive) {
        return new ObservedHazard(
            id,
            type,
            severity,
            intensity01,
            centerX,
            centerZ,
            startX,
            startZ,
            endX,
            endZ,
            radiusMeters,
            lengthMeters,
            headingDegrees,
            observedAtSeconds,
            lastObservedAtSeconds,
            expiresAtSeconds,
            nextActive,
            sourceStormId,
            sourceTornadoId);
    }

    private static double distanceToSegment(double px, double pz, double ax, double az, double bx, double bz) {
        double dx = bx - ax;
        double dz = bz - az;
        double lengthSq = dx * dx + dz * dz;
        if (lengthSq <= 1.0E-12D) return Math.hypot(px - ax, pz - az);
        double t = ((px - ax) * dx + (pz - az) * dz) / lengthSq;
        t = Math.max(0.0D, Math.min(1.0D, t));
        double cx = ax + dx * t;
        double cz = az + dz * t;
        return Math.hypot(px - cx, pz - cz);
    }

    static double normalizeHeading(double degrees) {
        if (!Double.isFinite(degrees)) return 0.0D;
        double value = degrees % 360.0D;
        if (value < 0.0D) value += 360.0D;
        if (value >= 360.0D) value -= 360.0D;
        return value;
    }

    static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }
}
