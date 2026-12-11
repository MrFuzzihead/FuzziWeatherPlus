package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Derives straight fronts from pairs of nearby air masses and keeps a small lifecycle for each derived pair.
 * New boundaries appear when two air masses come within pairing distance, strengthen over a short formation time,
 * follow the mass pair as it moves, and decay when the pair separates. This is still a geometric frontogenesis model,
 * not a convergence solver.
 */
public final class AirMassFrontField implements FrontSource {

    private static final double DEFAULT_LIFETIME_SECONDS = 1800.0D;
    private static final double DEFAULT_FORMATION_SECONDS = 120.0D;
    private static final double DEFAULT_DECAY_PER_SECOND = 0.02D;
    private static final double DEFAULT_MISSING_GRACE_SECONDS = 60.0D;

    private final AirMassField masses;
    private final double widthMeters;
    private final double maxPairDistanceMeters;
    private final double lifetimeSeconds;
    private final double formationSeconds;
    private final double decayPerSecond;
    private final double missingGraceSeconds;
    private final List<TrackedFront> tracked = new ArrayList<TrackedFront>();
    private final FrontField fronts = new FrontField();

    public AirMassFrontField(AirMassField masses, double widthMeters, double maxPairDistanceMeters) {
        this(
            masses,
            widthMeters,
            maxPairDistanceMeters,
            DEFAULT_LIFETIME_SECONDS,
            DEFAULT_FORMATION_SECONDS,
            DEFAULT_DECAY_PER_SECOND,
            DEFAULT_MISSING_GRACE_SECONDS);
    }

    public AirMassFrontField(AirMassField masses, double widthMeters, double maxPairDistanceMeters,
        double lifetimeSeconds, double formationSeconds, double decayPerSecond, double missingGraceSeconds) {
        if (masses == null) throw new IllegalArgumentException("masses");
        if (widthMeters <= 0.0D) throw new IllegalArgumentException("widthMeters must be positive");
        if (maxPairDistanceMeters <= 0.0D) {
            throw new IllegalArgumentException("maxPairDistanceMeters must be positive");
        }
        if (!(lifetimeSeconds > 0.0D) || !Double.isFinite(lifetimeSeconds)) {
            throw new IllegalArgumentException("lifetimeSeconds must be finite and positive");
        }
        if (formationSeconds <= 0.0D || !Double.isFinite(formationSeconds)) {
            throw new IllegalArgumentException("formationSeconds must be finite and positive");
        }
        if (decayPerSecond < 0.0D || !Double.isFinite(decayPerSecond)) {
            throw new IllegalArgumentException("decayPerSecond must be finite and non-negative");
        }
        if (missingGraceSeconds < 0.0D || !Double.isFinite(missingGraceSeconds)) {
            throw new IllegalArgumentException("missingGraceSeconds must be finite and non-negative");
        }
        this.masses = masses;
        this.widthMeters = widthMeters;
        this.maxPairDistanceMeters = maxPairDistanceMeters;
        this.lifetimeSeconds = lifetimeSeconds;
        this.formationSeconds = formationSeconds;
        this.decayPerSecond = decayPerSecond;
        this.missingGraceSeconds = missingGraceSeconds;
        rebuild();
    }

    /** Rebuilds the derived geometry without advancing lifecycle time. */
    public void rebuild() {
        rebuild(0.0D);
    }

    /**
     * Rebuilds the derived geometry and advances the lifecycle by {@code seconds}. New pairs appear immediately at
     * their proximity strength; existing pairs blend toward their new geometry and strength.
     */
    public void rebuild(double seconds) {
        List<TargetFront> targets = targets();
        Map<Long, TargetFront> byPair = new LinkedHashMap<Long, TargetFront>();
        for (TargetFront target : targets) {
            byPair.put(pairKey(target.coldId, target.warmId), target);
        }

        for (int i = tracked.size() - 1; i >= 0; i--) {
            TrackedFront front = tracked.get(i);
            TargetFront target = byPair.remove(pairKey(front.coldId, front.warmId));
            if (target == null) {
                front.missingSeconds += seconds;
                if (seconds > 0.0D) front.strength = Math.max(0.0D, front.strength - decayPerSecond * seconds);
                if (front.strength <= 0.0D || front.missingSeconds > missingGraceSeconds) tracked.remove(i);
                continue;
            }

            front.missingSeconds = 0.0D;
            if (seconds > 0.0D) {
                front.ageSeconds += seconds;
                double blend = Math.min(1.0D, seconds / formationSeconds);
                front.strength += (target.strength - front.strength) * blend;
            }
            front.updateGeometry(target);
            if (front.ageSeconds >= lifetimeSeconds || front.strength <= 1.0E-6D) tracked.remove(i);
        }

        for (TargetFront target : byPair.values()) {
            tracked.add(new TrackedFront(target));
        }

        fronts.clear();
        for (TrackedFront front : tracked) {
            Front derived = new Front(
                front.x,
                front.z,
                front.directionX,
                front.directionZ,
                widthMeters,
                front.warmTemperatureOffsetCelsius,
                front.coldTemperatureOffsetCelsius,
                front.coldHumidityOffset,
                front.coldPressureOffsetHpa,
                front.velocityXMps,
                front.velocityZMps,
                front.strength,
                0.0D,
                lifetimeSeconds,
                front.kind,
                front.halfLengthMeters);
            derived.setAgeSeconds(front.ageSeconds);
            fronts.add(derived);
        }
    }

    /** Convenience helper for callers that only advance the masses without a wind field. */
    public void advance(double seconds, WindSource wind, double windScale) {
        masses.advance(seconds, wind, windScale);
        rebuild(seconds);
    }

    /** Clears derived tracking, used when restoring a synoptic snapshot. */
    public void clear() {
        tracked.clear();
        fronts.clear();
    }

    public List<Snapshot> snapshot() {
        List<Snapshot> result = new ArrayList<Snapshot>();
        for (TrackedFront front : tracked) {
            result.add(
                new Snapshot(
                    front.coldId,
                    front.warmId,
                    front.x,
                    front.z,
                    front.directionX,
                    front.directionZ,
                    front.strength,
                    front.ageSeconds,
                    front.missingSeconds,
                    front.velocityXMps,
                    front.velocityZMps,
                    front.kind,
                    front.halfLengthMeters,
                    front.warmTemperatureOffsetCelsius,
                    front.coldTemperatureOffsetCelsius,
                    front.coldHumidityOffset,
                    front.coldPressureOffsetHpa));
        }
        return result;
    }

    public void restore(List<Snapshot> snapshots) {
        tracked.clear();
        for (Snapshot snapshot : snapshots) tracked.add(new TrackedFront(snapshot));
        fronts.clear();
        for (TrackedFront front : tracked) {
            Front derived = new Front(
                front.x,
                front.z,
                front.directionX,
                front.directionZ,
                widthMeters,
                front.warmTemperatureOffsetCelsius,
                front.coldTemperatureOffsetCelsius,
                front.coldHumidityOffset,
                front.coldPressureOffsetHpa,
                front.velocityXMps,
                front.velocityZMps,
                front.strength,
                0.0D,
                lifetimeSeconds,
                front.kind,
                front.halfLengthMeters);
            derived.setAgeSeconds(front.ageSeconds);
            fronts.add(derived);
        }
    }

    public FrontField fronts() {
        return fronts;
    }

    public int trackedCount() {
        return tracked.size();
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        return fronts.sample(x, z, timeSeconds);
    }

    private List<TargetFront> targets() {
        List<TargetFront> result = new ArrayList<TargetFront>();
        List<AirMass> source = masses.masses();
        for (int i = 0; i < source.size(); i++) {
            AirMass first = source.get(i);
            for (int j = i + 1; j < source.size(); j++) {
                AirMass second = source.get(j);
                double dx = second.x() - first.x();
                double dz = second.z() - first.z();
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance <= 1.0E-6D || distance > maxPairDistanceMeters) continue;

                AirMass cold = first.temperatureOffsetCelsius() <= second.temperatureOffsetCelsius() ? first : second;
                AirMass warm = cold == first ? second : first;
                double normalX = (cold.x() - warm.x()) / distance;
                double normalZ = (cold.z() - warm.z()) / distance;
                // Front.normal = (-directionZ, directionX); make it point toward the cold mass.
                double directionX = normalZ;
                double directionZ = -normalX;
                double midpointX = (cold.x() + warm.x()) * 0.5D;
                double midpointZ = (cold.z() + warm.z()) * 0.5D;
                double strength = 1.0D - distance / maxPairDistanceMeters;
                double approach = (cold.velocityXMps() - warm.velocityXMps()) * (warm.x() - cold.x())
                    + (cold.velocityZMps() - warm.velocityZMps()) * (warm.z() - cold.z());
                FrontKind kind = approach >= 0.0D ? FrontKind.COLD : FrontKind.WARM;
                double halfLength = halfChordLength(cold, warm, distance);
                result.add(
                    new TargetFront(
                        cold.id(),
                        warm.id(),
                        midpointX,
                        midpointZ,
                        directionX,
                        directionZ,
                        strength,
                        (cold.velocityXMps() + warm.velocityXMps()) * 0.5D,
                        (cold.velocityZMps() + warm.velocityZMps()) * 0.5D,
                        kind,
                        halfLength,
                        cold.temperatureOffsetCelsius() - warm.temperatureOffsetCelsius(),
                        cold.humidityOffset() - warm.humidityOffset(),
                        cold.pressureOffsetHpa() - warm.pressureOffsetHpa()));
            }
        }
        return result;
    }

    /**
     * Half of the overlapping-circle chord. When the circles do not overlap, retain a short finite boundary for
     * the existing proximity model instead of reverting to an infinite line.
     */
    private static double halfChordLength(AirMass cold, AirMass warm, double distance) {
        double coldRadius = cold.radiusMeters();
        double warmRadius = warm.radiusMeters();
        if (distance < coldRadius + warmRadius && distance > Math.abs(coldRadius - warmRadius)) {
            double along = (distance * distance + coldRadius * coldRadius - warmRadius * warmRadius)
                / (2.0D * distance);
            double half = Math.sqrt(Math.max(0.0D, coldRadius * coldRadius - along * along));
            if (half > 1.0D) return half;
        }
        return Math.max(1.0D, Math.min(coldRadius, warmRadius) * 0.5D);
    }

    private static long pairKey(long first, long second) {
        long low = Math.min(first, second);
        long high = Math.max(first, second);
        return low * 1_000_003L ^ high;
    }

    private static final class TargetFront {

        private final long coldId;
        private final long warmId;
        private final double x;
        private final double z;
        private final double directionX;
        private final double directionZ;
        private final double strength;
        private final double velocityXMps;
        private final double velocityZMps;
        private final FrontKind kind;
        private final double halfLengthMeters;
        private final double warmTemperatureOffsetCelsius;
        private final double coldTemperatureOffsetCelsius;
        private final double coldHumidityOffset;
        private final double coldPressureOffsetHpa;

        private TargetFront(long coldId, long warmId, double x, double z, double directionX, double directionZ,
            double strength, double velocityXMps, double velocityZMps, FrontKind kind, double halfLengthMeters,
            double coldTemperatureOffsetCelsius, double coldHumidityOffset, double coldPressureOffsetHpa) {
            this.coldId = coldId;
            this.warmId = warmId;
            this.x = x;
            this.z = z;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.strength = strength;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
            this.kind = kind;
            this.halfLengthMeters = halfLengthMeters;
            this.warmTemperatureOffsetCelsius = 0.0D;
            this.coldTemperatureOffsetCelsius = coldTemperatureOffsetCelsius;
            this.coldHumidityOffset = coldHumidityOffset;
            this.coldPressureOffsetHpa = coldPressureOffsetHpa;
        }
    }

    public static final class Snapshot {

        public final long coldId;
        public final long warmId;
        public final double x;
        public final double z;
        public final double directionX;
        public final double directionZ;
        public final double strength;
        public final double ageSeconds;
        public final double missingSeconds;
        public final double velocityXMps;
        public final double velocityZMps;
        public final FrontKind kind;
        public final double halfLengthMeters;
        public final double warmTemperatureOffsetCelsius;
        public final double coldTemperatureOffsetCelsius;
        public final double coldHumidityOffset;
        public final double coldPressureOffsetHpa;

        public Snapshot(long coldId, long warmId, double x, double z, double directionX, double directionZ,
            double strength, double ageSeconds, double missingSeconds, double velocityXMps, double velocityZMps,
            FrontKind kind, double halfLengthMeters, double warmTemperatureOffsetCelsius,
            double coldTemperatureOffsetCelsius, double coldHumidityOffset, double coldPressureOffsetHpa) {
            this.coldId = coldId;
            this.warmId = warmId;
            this.x = x;
            this.z = z;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.strength = strength;
            this.ageSeconds = ageSeconds;
            this.missingSeconds = missingSeconds;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
            this.kind = kind;
            this.halfLengthMeters = halfLengthMeters;
            this.warmTemperatureOffsetCelsius = warmTemperatureOffsetCelsius;
            this.coldTemperatureOffsetCelsius = coldTemperatureOffsetCelsius;
            this.coldHumidityOffset = coldHumidityOffset;
            this.coldPressureOffsetHpa = coldPressureOffsetHpa;
        }
    }

    private static final class TrackedFront {

        private final long coldId;
        private final long warmId;
        private double x;
        private double z;
        private double directionX;
        private double directionZ;
        private double strength;
        private double ageSeconds;
        private double missingSeconds;
        private double velocityXMps;
        private double velocityZMps;
        private FrontKind kind;
        private double halfLengthMeters;
        private double warmTemperatureOffsetCelsius;
        private double coldTemperatureOffsetCelsius;
        private double coldHumidityOffset;
        private double coldPressureOffsetHpa;

        private TrackedFront(TargetFront target) {
            this.coldId = target.coldId;
            this.warmId = target.warmId;
            this.strength = target.strength;
            updateGeometry(target);
        }

        private TrackedFront(Snapshot snapshot) {
            this.coldId = snapshot.coldId;
            this.warmId = snapshot.warmId;
            this.x = snapshot.x;
            this.z = snapshot.z;
            this.directionX = snapshot.directionX;
            this.directionZ = snapshot.directionZ;
            this.strength = snapshot.strength;
            this.ageSeconds = snapshot.ageSeconds;
            this.missingSeconds = snapshot.missingSeconds;
            this.velocityXMps = snapshot.velocityXMps;
            this.velocityZMps = snapshot.velocityZMps;
            this.kind = snapshot.kind;
            this.halfLengthMeters = snapshot.halfLengthMeters;
            this.warmTemperatureOffsetCelsius = snapshot.warmTemperatureOffsetCelsius;
            this.coldTemperatureOffsetCelsius = snapshot.coldTemperatureOffsetCelsius;
            this.coldHumidityOffset = snapshot.coldHumidityOffset;
            this.coldPressureOffsetHpa = snapshot.coldPressureOffsetHpa;
        }

        private void updateGeometry(TargetFront target) {
            this.x = target.x;
            this.z = target.z;
            this.directionX = target.directionX;
            this.directionZ = target.directionZ;
            this.velocityXMps = target.velocityXMps;
            this.velocityZMps = target.velocityZMps;
            this.kind = target.kind;
            this.halfLengthMeters = target.halfLengthMeters;
            this.warmTemperatureOffsetCelsius = target.warmTemperatureOffsetCelsius;
            this.coldTemperatureOffsetCelsius = target.coldTemperatureOffsetCelsius;
            this.coldHumidityOffset = target.coldHumidityOffset;
            this.coldPressureOffsetHpa = target.coldPressureOffsetHpa;
        }
    }
}
