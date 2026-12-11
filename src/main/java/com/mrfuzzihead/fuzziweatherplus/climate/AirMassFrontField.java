package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Derives straight fronts from pairs of nearby air masses. This is a first interaction model: boundaries are
 * rebuilt from the masses' positions and type offsets rather than hand-authored. It is deliberately simpler than a
 * curved frontogenesis solver.
 */
public final class AirMassFrontField implements FrontSource {

    private final AirMassField masses;
    private final double widthMeters;
    private final double maxPairDistanceMeters;
    private final FrontField fronts = new FrontField();

    public AirMassFrontField(AirMassField masses, double widthMeters, double maxPairDistanceMeters) {
        if (masses == null) throw new IllegalArgumentException("masses");
        if (widthMeters <= 0.0D) throw new IllegalArgumentException("widthMeters must be positive");
        if (maxPairDistanceMeters <= 0.0D) {
            throw new IllegalArgumentException("maxPairDistanceMeters must be positive");
        }
        this.masses = masses;
        this.widthMeters = widthMeters;
        this.maxPairDistanceMeters = maxPairDistanceMeters;
        rebuild();
    }

    public void rebuild() {
        fronts.clear();
        for (int i = 0; i < masses.masses()
            .size(); i++) {
            AirMass first = masses.masses()
                .get(i);
            for (int j = i + 1; j < masses.masses()
                .size(); j++) {
                AirMass second = masses.masses()
                    .get(j);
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
                fronts.add(
                    new Front(
                        midpointX,
                        midpointZ,
                        directionX,
                        directionZ,
                        widthMeters,
                        0.0D,
                        cold.temperatureOffsetCelsius() - warm.temperatureOffsetCelsius(),
                        cold.humidityOffset() - warm.humidityOffset(),
                        cold.pressureOffsetHpa() - warm.pressureOffsetHpa(),
                        (cold.velocityXMps() + warm.velocityXMps()) * 0.5D,
                        (cold.velocityZMps() + warm.velocityZMps()) * 0.5D,
                        strength,
                        0.0D,
                        Double.POSITIVE_INFINITY,
                        kind,
                        halfLength));
            }
        }
    }

    public void advance(double seconds, WindSource wind, double windScale) {
        masses.advance(seconds, wind, windScale);
        rebuild();
    }

    public FrontField fronts() {
        return fronts;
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

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        return fronts.sample(x, z, timeSeconds);
    }
}
