package com.mrfuzzihead.fuzziweatherplus.climate;

/** A moving, circular high/low pressure anomaly. */
public final class PressureSystem {

    private final long id;
    private final PressureKind kind;
    private final double radiusMeters;
    private double peakDeltaHpa;
    private final double velocityXMps;
    private final double velocityZMps;

    private double x;
    private double z;

    public PressureSystem(long id, PressureKind kind, double x, double z, double radiusMeters, double peakDeltaHpa,
        double velocityXMps, double velocityZMps) {
        if (radiusMeters <= 0.0D) throw new IllegalArgumentException("radiusMeters must be positive");
        this.id = id;
        this.kind = kind;
        this.x = x;
        this.z = z;
        this.radiusMeters = radiusMeters;
        this.peakDeltaHpa = peakDeltaHpa;
        this.velocityXMps = velocityXMps;
        this.velocityZMps = velocityZMps;
    }

    public void advance(double seconds) {
        x += velocityXMps * seconds;
        z += velocityZMps * seconds;
    }

    /**
     * Advances with optional wind steering. The system keeps {@code 1 - steering} of its own velocity and adds
     * {@code steering} of the supplied wind, capped to {@code maxSpeedMps}. Steering 0 is identical to the legacy
     * {@link #advance(double)} path.
     */
    public void advance(double seconds, WindSource wind, double steering, double maxSpeedMps, double timeSeconds) {
        double blend = clamp01(steering);
        double effectiveX = velocityXMps;
        double effectiveZ = velocityZMps;
        if (wind != null && blend > 0.0D) {
            double windX = wind.windXMps(x, z, timeSeconds);
            double windZ = wind.windZMps(x, z, timeSeconds);
            effectiveX = velocityXMps * (1.0D - blend) + windX * blend;
            effectiveZ = velocityZMps * (1.0D - blend) + windZ * blend;
            if (Double.isNaN(effectiveX) || Double.isInfinite(effectiveX)) effectiveX = velocityXMps;
            if (Double.isNaN(effectiveZ) || Double.isInfinite(effectiveZ)) effectiveZ = velocityZMps;
            double cap = Math.max(0.0D, maxSpeedMps);
            if (cap > 0.0D) {
                double speed = Math.hypot(effectiveX, effectiveZ);
                if (speed > cap && speed > 1.0E-12D) {
                    double scale = cap / speed;
                    effectiveX *= scale;
                    effectiveZ *= scale;
                }
            }
        }
        x += effectiveX * seconds;
        z += effectiveZ * seconds;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    /** Applies bounded baroclinic deepening/filling (hPa) while keeping the sign of the pressure anomaly. */
    public void adjustPeakDeltaHpa(double deltaHpa, double maxAbsHpa) {
        if (!Double.isFinite(deltaHpa)) return;
        double cap = Math.max(0.0D, maxAbsHpa);
        double next = peakDeltaHpa + deltaHpa;
        if (!Double.isFinite(next)) return;
        if (cap > 0.0D) {
            if (next > cap) next = cap;
            else if (next < -cap) next = -cap;
            if (kind == PressureKind.LOW && next > 0.0D) next = -Math.abs(next);
            if (kind == PressureKind.HIGH && next < 0.0D) next = Math.abs(next);
        }
        peakDeltaHpa = next;
    }

    public double pressureOffsetHpa(double sampleX, double sampleZ) {
        double dx = sampleX - x;
        double dz = sampleZ - z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance >= radiusMeters) return 0.0D;
        double t = 1.0D - distance / radiusMeters;
        return peakDeltaHpa * t * t * (3.0D - 2.0D * t);
    }

    public long id() {
        return id;
    }

    public PressureKind kind() {
        return kind;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double radiusMeters() {
        return radiusMeters;
    }

    public double peakDeltaHpa() {
        return peakDeltaHpa;
    }

    public double velocityXMps() {
        return velocityXMps;
    }

    public double velocityZMps() {
        return velocityZMps;
    }

    public Snapshot snapshot() {
        return new Snapshot(id, kind, x, z, radiusMeters, peakDeltaHpa, velocityXMps, velocityZMps);
    }

    public static PressureSystem fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        return new PressureSystem(
            snapshot.id,
            snapshot.kind,
            snapshot.x,
            snapshot.z,
            snapshot.radiusMeters,
            snapshot.peakDeltaHpa,
            snapshot.velocityXMps,
            snapshot.velocityZMps);
    }

    public static final class Snapshot {

        public final long id;
        public final PressureKind kind;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double peakDeltaHpa;
        public final double velocityXMps;
        public final double velocityZMps;

        public Snapshot(long id, PressureKind kind, double x, double z, double radiusMeters, double peakDeltaHpa,
            double velocityXMps, double velocityZMps) {
            this.id = id;
            this.kind = kind;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.peakDeltaHpa = peakDeltaHpa;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
        }
    }
}
