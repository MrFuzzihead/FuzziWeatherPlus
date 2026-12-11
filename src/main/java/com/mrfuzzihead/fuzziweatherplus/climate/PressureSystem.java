package com.mrfuzzihead.fuzziweatherplus.climate;

/** A moving, circular high/low pressure anomaly. */
public final class PressureSystem {

    private final long id;
    private final PressureKind kind;
    private final double radiusMeters;
    private final double peakDeltaHpa;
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
