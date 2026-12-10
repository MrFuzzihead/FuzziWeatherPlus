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
}
