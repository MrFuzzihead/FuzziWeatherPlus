package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Derives a narrow gust-front anomaly from the leading edge of each storm cold pool. The cold pool itself remains
 * the interior temperature/humidity/pressure anomaly; this source adds the sharper boundary that a storm outflow
 * produces at its edge, including an outward radial wind component.
 */
public final class ColdPoolFrontSource implements FrontSource {

    private static final double DEFAULT_WIDTH_METERS = 48.0D;
    private static final double DEFAULT_TEMPERATURE_FRACTION = 0.35D;
    private static final double DEFAULT_HUMIDITY_FRACTION = 0.35D;
    private static final double DEFAULT_PRESSURE_FRACTION = 0.50D;
    private static final double DEFAULT_LIFT_FRACTION = 0.80D;
    private static final double DEFAULT_WIND_MPS = 12.0D;

    private final ColdPoolField pools;
    private final double widthMeters;
    private final double temperatureFraction;
    private final double humidityFraction;
    private final double pressureFraction;
    private final double liftFraction;
    private final double windMps;

    public ColdPoolFrontSource(ColdPoolField pools) {
        this(pools, DEFAULT_WIDTH_METERS);
    }

    public ColdPoolFrontSource(ColdPoolField pools, ClimateTuning.Front tuning) {
        this(
            pools,
            tuning.gustFrontWidthMeters,
            tuning.gustFrontTemperatureFraction,
            tuning.gustFrontHumidityFraction,
            tuning.gustFrontPressureFraction,
            tuning.gustFrontLiftFraction,
            tuning.gustFrontWindMps);
    }

    public ColdPoolFrontSource(ColdPoolField pools, double widthMeters) {
        this(
            pools,
            widthMeters,
            DEFAULT_TEMPERATURE_FRACTION,
            DEFAULT_HUMIDITY_FRACTION,
            DEFAULT_PRESSURE_FRACTION,
            DEFAULT_LIFT_FRACTION,
            DEFAULT_WIND_MPS);
    }

    public ColdPoolFrontSource(ColdPoolField pools, double widthMeters, double temperatureFraction,
        double humidityFraction, double pressureFraction) {
        this(
            pools,
            widthMeters,
            temperatureFraction,
            humidityFraction,
            pressureFraction,
            DEFAULT_LIFT_FRACTION,
            DEFAULT_WIND_MPS);
    }

    public ColdPoolFrontSource(ColdPoolField pools, double widthMeters, double temperatureFraction,
        double humidityFraction, double pressureFraction, double liftFraction) {
        this(
            pools,
            widthMeters,
            temperatureFraction,
            humidityFraction,
            pressureFraction,
            liftFraction,
            DEFAULT_WIND_MPS);
    }

    public ColdPoolFrontSource(ColdPoolField pools, double widthMeters, double temperatureFraction,
        double humidityFraction, double pressureFraction, double liftFraction, double windMps) {
        if (pools == null) throw new IllegalArgumentException("pools");
        if (widthMeters <= 0.0D || !Double.isFinite(widthMeters)) {
            throw new IllegalArgumentException("widthMeters must be finite and positive");
        }
        this.pools = pools;
        this.widthMeters = widthMeters;
        this.temperatureFraction = Math.max(0.0D, temperatureFraction);
        this.humidityFraction = Math.max(0.0D, humidityFraction);
        this.pressureFraction = Math.max(0.0D, pressureFraction);
        this.liftFraction = Math.max(0.0D, liftFraction);
        this.windMps = Math.max(0.0D, windMps);
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        ColdPool strongest = null;
        double influence = 0.0D;
        for (ColdPool pool : pools.pools()) {
            double candidate = boundaryInfluence(pool, x, z);
            if (candidate > influence) {
                influence = candidate;
                strongest = pool;
            }
        }
        if (strongest == null) return FrontSample.NONE;
        double dx = x - strongest.x();
        double dz = z - strongest.z();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double windX = 0.0D;
        double windZ = 0.0D;
        if (distance > 1.0E-9D) {
            double wind = influence * windMps;
            windX = dx / distance * wind;
            windZ = dz / distance * wind;
        }
        return new FrontSample(
            strongest.temperatureOffsetCelsius() * temperatureFraction * influence,
            strongest.humidityOffset() * humidityFraction * influence,
            strongest.pressureOffsetHpa() * pressureFraction * influence,
            influence * liftFraction,
            windX,
            windZ);
    }

    private double boundaryInfluence(ColdPool pool, double x, double z) {
        double dx = x - pool.x();
        double dz = z - pool.z();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double distanceFromEdge = Math.abs(distance - pool.radiusMeters());
        double halfWidth = widthMeters * 0.5D;
        if (distanceFromEdge >= halfWidth) return 0.0D;
        double t = 1.0D - distanceFromEdge / halfWidth;
        return t * t * (3.0D - 2.0D * t);
    }

    public double widthMeters() {
        return widthMeters;
    }
}
