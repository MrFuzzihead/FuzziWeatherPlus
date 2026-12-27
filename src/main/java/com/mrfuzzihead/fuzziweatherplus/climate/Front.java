package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * A moving straight frontal boundary with a cold side and a warm side. The default is an infinite line; a finite
 * half-length can be supplied for segmented or polyline fronts. Width and temperature/humidity/pressure offsets
 * remain the core anomaly representation.
 */
public final class Front {

    private final double widthMeters;
    private final double warmTemperatureOffsetCelsius;
    private final double coldTemperatureOffsetCelsius;
    private final double coldHumidityOffset;
    private final double coldPressureOffsetHpa;
    private final double velocityXMps;
    private final double velocityZMps;
    private final double decayPerSecond;
    private final double lifetimeSeconds;
    private final FrontKind kind;
    private final double halfLengthMeters;

    private double strength;
    private double ageSeconds;

    private double x;
    private double z;
    private double directionX;
    private double directionZ;

    public Front(double x, double z, double directionX, double directionZ, double widthMeters,
        double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
        double coldPressureOffsetHpa, double velocityXMps, double velocityZMps) {
        this(
            x,
            z,
            directionX,
            directionZ,
            widthMeters,
            warmTemperatureOffsetCelsius,
            coldTemperatureOffsetCelsius,
            coldHumidityOffset,
            coldPressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            1.0D,
            0.0D,
            Double.POSITIVE_INFINITY,
            FrontKind.COLD);
    }

    public Front(double x, double z, double directionX, double directionZ, double widthMeters,
        double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
        double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength) {
        this(
            x,
            z,
            directionX,
            directionZ,
            widthMeters,
            warmTemperatureOffsetCelsius,
            coldTemperatureOffsetCelsius,
            coldHumidityOffset,
            coldPressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            strength,
            0.0D,
            Double.POSITIVE_INFINITY,
            FrontKind.COLD);
    }

    public Front(double x, double z, double directionX, double directionZ, double widthMeters,
        double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
        double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength, FrontKind kind) {
        this(
            x,
            z,
            directionX,
            directionZ,
            widthMeters,
            warmTemperatureOffsetCelsius,
            coldTemperatureOffsetCelsius,
            coldHumidityOffset,
            coldPressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            strength,
            0.0D,
            Double.POSITIVE_INFINITY,
            kind);
    }

    public Front(double x, double z, double directionX, double directionZ, double widthMeters,
        double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
        double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength, double decayPerSecond,
        double lifetimeSeconds) {
        this(
            x,
            z,
            directionX,
            directionZ,
            widthMeters,
            warmTemperatureOffsetCelsius,
            coldTemperatureOffsetCelsius,
            coldHumidityOffset,
            coldPressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            strength,
            decayPerSecond,
            lifetimeSeconds,
            FrontKind.COLD);
    }

    public Front(double x, double z, double directionX, double directionZ, double widthMeters,
        double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
        double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength, double decayPerSecond,
        double lifetimeSeconds, FrontKind kind) {
        this(
            x,
            z,
            directionX,
            directionZ,
            widthMeters,
            warmTemperatureOffsetCelsius,
            coldTemperatureOffsetCelsius,
            coldHumidityOffset,
            coldPressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            strength,
            decayPerSecond,
            lifetimeSeconds,
            kind,
            Double.POSITIVE_INFINITY);
    }

    public Front(double x, double z, double directionX, double directionZ, double widthMeters,
        double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
        double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength, double decayPerSecond,
        double lifetimeSeconds, FrontKind kind, double halfLengthMeters) {
        if (widthMeters <= 0.0D) throw new IllegalArgumentException("widthMeters must be positive");
        if (!(halfLengthMeters > 0.0D)) throw new IllegalArgumentException("halfLengthMeters must be positive");
        double length = Math.sqrt(directionX * directionX + directionZ * directionZ);
        if (length < 1.0E-9D) throw new IllegalArgumentException("front direction must be non-zero");
        this.x = x;
        this.z = z;
        this.directionX = directionX / length;
        this.directionZ = directionZ / length;
        this.widthMeters = widthMeters;
        this.warmTemperatureOffsetCelsius = warmTemperatureOffsetCelsius;
        this.coldTemperatureOffsetCelsius = coldTemperatureOffsetCelsius;
        this.coldHumidityOffset = coldHumidityOffset;
        this.coldPressureOffsetHpa = coldPressureOffsetHpa;
        this.velocityXMps = velocityXMps;
        this.velocityZMps = velocityZMps;
        this.strength = Math.max(0.0D, Math.min(1.0D, strength));
        this.decayPerSecond = Math.max(0.0D, decayPerSecond);
        this.lifetimeSeconds = lifetimeSeconds <= 0.0D ? Double.POSITIVE_INFINITY : lifetimeSeconds;
        this.kind = kind == null ? FrontKind.COLD : kind;
        this.halfLengthMeters = halfLengthMeters;
    }

    public void advance(double seconds) {
        ageSeconds += seconds;
        if (ageSeconds >= lifetimeSeconds) {
            strength = 0.0D;
        } else {
            strength = Math.max(0.0D, strength - decayPerSecond * seconds);
        }
        x += velocityXMps * seconds;
        z += velocityZMps * seconds;
    }

    public void advance(double seconds, WindSource wind, double windScale) {
        advance(seconds, wind, windScale, 0.0D);
    }

    /** Time-aware advection overload used when a moving jet or pressure field steers synoptic fronts. */
    public void advance(double seconds, WindSource wind, double windScale, double timeSeconds) {
        ageSeconds += seconds;
        if (ageSeconds >= lifetimeSeconds) {
            strength = 0.0D;
        } else {
            strength = Math.max(0.0D, strength - decayPerSecond * seconds);
        }
        x += (velocityXMps + wind.windXMps(x, z, timeSeconds) * windScale) * seconds;
        z += (velocityZMps + wind.windZMps(x, z, timeSeconds) * windScale) * seconds;
    }

    public FrontSample sample(double sampleX, double sampleZ) {
        if (Double.isFinite(halfLengthMeters)) {
            double alongTrack = (sampleX - x) * directionX + (sampleZ - z) * directionZ;
            if (Math.abs(alongTrack) > halfLengthMeters) return FrontSample.NONE;
        }
        double normalX = -directionZ;
        double normalZ = directionX;
        double signedDistance = (sampleX - x) * normalX + (sampleZ - z) * normalZ;
        double t = smoothstep((signedDistance + widthMeters * 0.5D) / widthMeters);
        double boundary = 1.0D - Math.min(1.0D, Math.abs(signedDistance) / widthMeters);
        return new FrontSample(
            (warmTemperatureOffsetCelsius + (coldTemperatureOffsetCelsius - warmTemperatureOffsetCelsius) * t)
                * strength,
            coldHumidityOffset * t * strength,
            coldPressureOffsetHpa * t * strength,
            smoothstep(boundary) * strength);
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double directionX() {
        return directionX;
    }

    public double directionZ() {
        return directionZ;
    }

    public double widthMeters() {
        return widthMeters;
    }

    public double decayPerSecond() {
        return decayPerSecond;
    }

    public double velocityXMps() {
        return velocityXMps;
    }

    public double velocityZMps() {
        return velocityZMps;
    }

    /** Bounded baroclinic frontogenesis/occlusion adjustment. */
    public void adjustStrength(double delta) {
        if (!Double.isFinite(delta)) return;
        double next = strength + delta;
        if (!Double.isFinite(next)) return;
        strength = Math.max(0.0D, Math.min(1.0D, next));
    }

    /** Moves the frontal boundary by a bounded displacement for coupled wave propagation. */
    public void shift(double dx, double dz) {
        if (!Double.isFinite(dx) || !Double.isFinite(dz)) return;
        x += dx;
        z += dz;
    }

    public double strength() {
        return strength;
    }

    public FrontKind kind() {
        return kind;
    }

    public double halfLengthMeters() {
        return halfLengthMeters;
    }

    public double ageSeconds() {
        return ageSeconds;
    }

    void setAgeSeconds(double ageSeconds) {
        this.ageSeconds = Math.max(0.0D, ageSeconds);
    }

    public double lifetimeSeconds() {
        return lifetimeSeconds;
    }

    public Snapshot snapshot() {
        return new Snapshot(
            x,
            z,
            directionX,
            directionZ,
            widthMeters,
            warmTemperatureOffsetCelsius,
            coldTemperatureOffsetCelsius,
            coldHumidityOffset,
            coldPressureOffsetHpa,
            velocityXMps,
            velocityZMps,
            strength,
            decayPerSecond,
            lifetimeSeconds,
            kind,
            halfLengthMeters,
            ageSeconds);
    }

    public static Front fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        Front front = new Front(
            snapshot.x,
            snapshot.z,
            snapshot.directionX,
            snapshot.directionZ,
            snapshot.widthMeters,
            snapshot.warmTemperatureOffsetCelsius,
            snapshot.coldTemperatureOffsetCelsius,
            snapshot.coldHumidityOffset,
            snapshot.coldPressureOffsetHpa,
            snapshot.velocityXMps,
            snapshot.velocityZMps,
            snapshot.strength,
            snapshot.decayPerSecond,
            snapshot.lifetimeSeconds,
            snapshot.kind,
            snapshot.halfLengthMeters);
        front.setAgeSeconds(snapshot.ageSeconds);
        return front;
    }

    public static final class Snapshot {

        public final double x;
        public final double z;
        public final double directionX;
        public final double directionZ;
        public final double widthMeters;
        public final double warmTemperatureOffsetCelsius;
        public final double coldTemperatureOffsetCelsius;
        public final double coldHumidityOffset;
        public final double coldPressureOffsetHpa;
        public final double velocityXMps;
        public final double velocityZMps;
        public final double strength;
        public final double decayPerSecond;
        public final double lifetimeSeconds;
        public final FrontKind kind;
        public final double halfLengthMeters;
        public final double ageSeconds;

        public Snapshot(double x, double z, double directionX, double directionZ, double widthMeters,
            double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
            double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength,
            double decayPerSecond, double lifetimeSeconds, FrontKind kind, double halfLengthMeters, double ageSeconds) {
            this.x = x;
            this.z = z;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.widthMeters = widthMeters;
            this.warmTemperatureOffsetCelsius = warmTemperatureOffsetCelsius;
            this.coldTemperatureOffsetCelsius = coldTemperatureOffsetCelsius;
            this.coldHumidityOffset = coldHumidityOffset;
            this.coldPressureOffsetHpa = coldPressureOffsetHpa;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
            this.strength = strength;
            this.decayPerSecond = decayPerSecond;
            this.lifetimeSeconds = lifetimeSeconds;
            this.kind = kind;
            this.halfLengthMeters = halfLengthMeters;
            this.ageSeconds = ageSeconds;
        }
    }

    public boolean isAlive() {
        return strength > 0.0D && ageSeconds < lifetimeSeconds;
    }

    public double warmTemperatureOffsetCelsius() {
        return warmTemperatureOffsetCelsius;
    }

    public double coldTemperatureOffsetCelsius() {
        return coldTemperatureOffsetCelsius;
    }

    public double coldHumidityOffset() {
        return coldHumidityOffset;
    }

    public double coldPressureOffsetHpa() {
        return coldPressureOffsetHpa;
    }

    private static double smoothstep(double value) {
        double t = Math.max(0.0D, Math.min(1.0D, value));
        return t * t * (3.0D - 2.0D * t);
    }
}
