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
    private double depthMeters;
    private double buoyancyDeficit;
    private double leadingEdgeMps;
    private double precipitationRate01;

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
        this.depthMeters = Math.max(4.0D, Math.abs(temperatureOffsetCelsius) * 12.0D + 16.0D);
        this.buoyancyDeficit = Math.max(0.0D, -temperatureOffsetCelsius) * 0.12D;
        this.leadingEdgeMps = Math.min(20.0D, Math.abs(temperatureOffsetCelsius) * 0.7D);
        this.precipitationRate01 = 0.0D;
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

    /** Updates the pool's depth, buoyancy and leading-edge speed from storm precipitation and downdraft. */
    public void updateDynamics(double dtSeconds, double precipitationRate01, double downdraft01, double moisture01) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) return;
        double precip = clamp01(precipitationRate01);
        double downdraft = clamp01(downdraft01);
        double moisture = clamp01(moisture01);
        this.precipitationRate01 = precip;
        double targetDepth = Math.min(900.0D, precip * 520.0D + downdraft * 260.0D);
        double response = Math.min(1.0D, dtSeconds / 120.0D);
        depthMeters += (targetDepth - depthMeters) * response;
        if (precip < 0.02D) depthMeters = Math.max(0.0D, depthMeters - dtSeconds * 0.15D);
        double evaporative = (1.0D - moisture) * 0.20D;
        buoyancyDeficit = Math.min(1.0D, Math.min(1.0D, depthMeters / 420.0D) * (0.55D + evaporative));
        leadingEdgeMps = Math.min(28.0D, Math.sqrt(Math.max(0.0D, depthMeters)) * (0.35D + 0.45D * downdraft));
    }

    public double strength01() {
        double thermal = Math.min(1.0D, Math.abs(temperatureOffsetCelsius) / 8.0D);
        double depth = Math.min(1.0D, depthMeters / 420.0D);
        return clamp01(0.35D * thermal + 0.45D * depth + (leadingEdgeMps / 28.0D) * 0.20D);
    }

    public double depthMeters() {
        return depthMeters;
    }

    public double buoyancyDeficit() {
        return buoyancyDeficit;
    }

    public double leadingEdgeMps() {
        return leadingEdgeMps;
    }

    public double precipitationRate01() {
        return precipitationRate01;
    }

    public boolean closureIsFinite() {
        return Double.isFinite(depthMeters) && Double.isFinite(buoyancyDeficit)
            && Double.isFinite(leadingEdgeMps)
            && Double.isFinite(strength01());
    }

    public Snapshot snapshot() {
        return new Snapshot(
            stormId,
            x,
            z,
            radiusMeters,
            temperatureOffsetCelsius,
            humidityOffset,
            pressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            depthMeters,
            buoyancyDeficit,
            leadingEdgeMps,
            precipitationRate01);
    }

    public static ColdPool fromSnapshot(Snapshot s) {
        if (s == null) throw new IllegalArgumentException("snapshot");
        ColdPool pool = new ColdPool(
            s.stormId,
            s.x,
            s.z,
            s.radiusMeters,
            s.temperatureOffsetCelsius,
            s.humidityOffset,
            s.pressureOffsetHpa,
            s.velocityXMps,
            s.velocityZMps);
        pool.depthMeters = s.depthMeters;
        pool.buoyancyDeficit = s.buoyancyDeficit;
        pool.leadingEdgeMps = s.leadingEdgeMps;
        pool.precipitationRate01 = s.precipitationRate01;
        return pool;
    }

    public static final class Snapshot {

        public final long stormId;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double temperatureOffsetCelsius;
        public final double humidityOffset;
        public final double pressureOffsetHpa;
        public final double velocityXMps;
        public final double velocityZMps;
        public final double depthMeters;
        public final double buoyancyDeficit;
        public final double leadingEdgeMps;
        public final double precipitationRate01;

        public Snapshot(long stormId, double x, double z, double radiusMeters, double temperatureOffsetCelsius,
            double humidityOffset, double pressureOffsetHpa, double velocityXMps, double velocityZMps,
            double depthMeters, double buoyancyDeficit, double leadingEdgeMps, double precipitationRate01) {
            this.stormId = stormId;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.temperatureOffsetCelsius = temperatureOffsetCelsius;
            this.humidityOffset = humidityOffset;
            this.pressureOffsetHpa = pressureOffsetHpa;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
            this.depthMeters = depthMeters;
            this.buoyancyDeficit = buoyancyDeficit;
            this.leadingEdgeMps = leadingEdgeMps;
            this.precipitationRate01 = precipitationRate01;
        }
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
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
