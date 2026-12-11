package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * A storm-scale cold-pool anomaly. It is an air-mass-like circular region with a smooth edge, but it is kept
 * separate from the synoptic air masses so storm outflow can later be attached to a storm object.
 */
public final class ColdPool {

    private final long stormId;
    private double radiusMeters;
    private double temperatureOffsetCelsius;
    private double humidityOffset;
    private double pressureOffsetHpa;
    private final double velocityXMps;
    private final double velocityZMps;

    private double x;
    private double z;

    public ColdPool(long stormId, double x, double z, double radiusMeters, double temperatureOffsetCelsius,
        double humidityOffset, double pressureOffsetHpa, double velocityXMps, double velocityZMps) {
        if (radiusMeters <= 0.0D) throw new IllegalArgumentException("radiusMeters must be positive");
        this.stormId = stormId;
        this.x = x;
        this.z = z;
        this.radiusMeters = radiusMeters;
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
        this.pressureOffsetHpa = pressureOffsetHpa;
        this.velocityXMps = velocityXMps;
        this.velocityZMps = velocityZMps;
    }

    public void advance(double seconds) {
        x += velocityXMps * seconds;
        z += velocityZMps * seconds;
    }

    public void setPosition(double x, double z) {
        this.x = x;
        this.z = z;
    }

    public void setRadiusMeters(double radiusMeters) {
        if (radiusMeters > 0.0D) this.radiusMeters = radiusMeters;
    }

    public void setAnomalies(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa) {
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
        this.pressureOffsetHpa = pressureOffsetHpa;
    }

    public double influenceAt(double sampleX, double sampleZ) {
        double dx = sampleX - x;
        double dz = sampleZ - z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance >= radiusMeters) return 0.0D;
        double t = 1.0D - distance / radiusMeters;
        return t * t * (3.0D - 2.0D * t);
    }

    public AirMassSample sample(double sampleX, double sampleZ) {
        double influence = influenceAt(sampleX, sampleZ);
        if (influence <= 0.0D) return AirMassSample.NONE;
        return new AirMassSample(
            temperatureOffsetCelsius * influence,
            humidityOffset * influence,
            pressureOffsetHpa * influence,
            influence);
    }

    public long stormId() {
        return stormId;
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

    public double temperatureOffsetCelsius() {
        return temperatureOffsetCelsius;
    }

    public double humidityOffset() {
        return humidityOffset;
    }

    public double pressureOffsetHpa() {
        return pressureOffsetHpa;
    }

    public double velocityXMps() {
        return velocityXMps;
    }

    public double velocityZMps() {
        return velocityZMps;
    }
}
