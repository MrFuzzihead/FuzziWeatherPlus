package com.mrfuzzihead.fuzziweatherplus.climate;

/** A moving, circular air-mass region with a smooth edge. */
public final class AirMass {

    private final long id;
    private final AirMassType type;
    private final double radiusMeters;
    private double temperatureOffsetCelsius;
    private double humidityOffset;
    private double pressureOffsetHpa;
    private final double velocityXMps;
    private final double velocityZMps;

    private double x;
    private double z;

    public AirMass(long id, AirMassType type, double x, double z, double radiusMeters, double velocityXMps,
        double velocityZMps) {
        this(
            id,
            type,
            x,
            z,
            radiusMeters,
            type.temperatureOffsetCelsius,
            type.humidityOffset,
            type.pressureOffsetHpa,
            velocityXMps,
            velocityZMps);
    }

    public AirMass(long id, AirMassType type, double x, double z, double radiusMeters, double temperatureOffsetCelsius,
        double humidityOffset, double pressureOffsetHpa, double velocityXMps, double velocityZMps) {
        if (radiusMeters <= 0.0D) throw new IllegalArgumentException("radiusMeters must be positive");
        this.id = id;
        this.type = type;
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

    public void advance(double seconds, WindSource wind, double windScale) {
        advance(seconds, wind, windScale, 0.0D);
    }

    /** Time-aware advection overload used when a moving jet or pressure field steers the synoptic flow. */
    public void advance(double seconds, WindSource wind, double windScale, double timeSeconds) {
        x += (velocityXMps + wind.windXMps(x, z, timeSeconds) * windScale) * seconds;
        z += (velocityZMps + wind.windZMps(x, z, timeSeconds) * windScale) * seconds;
    }

    /** Applies bounded baroclinic mixing/advection changes while preserving finite air-mass offsets. */
    public void adjustOffsets(double temperatureDeltaC, double humidityDelta01, double pressureDeltaHpa,
        double maxAbsTemperatureC, double maxAbsHumidity01, double maxAbsPressureHpa) {
        double maxT = Math.max(0.0D, maxAbsTemperatureC);
        double maxH = Math.max(0.0D, maxAbsHumidity01);
        double maxP = Math.max(0.0D, maxAbsPressureHpa);
        double t = temperatureOffsetCelsius + (Double.isFinite(temperatureDeltaC) ? temperatureDeltaC : 0.0D);
        double h = humidityOffset + (Double.isFinite(humidityDelta01) ? humidityDelta01 : 0.0D);
        double p = pressureOffsetHpa + (Double.isFinite(pressureDeltaHpa) ? pressureDeltaHpa : 0.0D);
        if (!Double.isFinite(t)) t = temperatureOffsetCelsius;
        if (!Double.isFinite(h)) h = humidityOffset;
        if (!Double.isFinite(p)) p = pressureOffsetHpa;
        temperatureOffsetCelsius = Math.max(-maxT, Math.min(maxT, t));
        humidityOffset = Math.max(-maxH, Math.min(maxH, h));
        pressureOffsetHpa = Math.max(-maxP, Math.min(maxP, p));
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

    public long id() {
        return id;
    }

    public AirMassType type() {
        return type;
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

    public Snapshot snapshot() {
        return new Snapshot(
            id,
            type,
            x,
            z,
            radiusMeters,
            temperatureOffsetCelsius,
            humidityOffset,
            pressureOffsetHpa,
            velocityXMps,
            velocityZMps);
    }

    public static AirMass fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        return new AirMass(
            snapshot.id,
            snapshot.type,
            snapshot.x,
            snapshot.z,
            snapshot.radiusMeters,
            snapshot.temperatureOffsetCelsius,
            snapshot.humidityOffset,
            snapshot.pressureOffsetHpa,
            snapshot.velocityXMps,
            snapshot.velocityZMps);
    }

    public static final class Snapshot {

        public final long id;
        public final AirMassType type;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double temperatureOffsetCelsius;
        public final double humidityOffset;
        public final double pressureOffsetHpa;
        public final double velocityXMps;
        public final double velocityZMps;

        public Snapshot(long id, AirMassType type, double x, double z, double radiusMeters,
            double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa, double velocityXMps,
            double velocityZMps) {
            this.id = id;
            this.type = type;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.temperatureOffsetCelsius = temperatureOffsetCelsius;
            this.humidityOffset = humidityOffset;
            this.pressureOffsetHpa = pressureOffsetHpa;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
        }
    }
}
