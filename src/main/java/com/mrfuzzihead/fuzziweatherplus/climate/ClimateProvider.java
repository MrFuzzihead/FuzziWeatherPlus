package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Minecraft-independent climate composition: biome baseline + elevation + time-of-day + season.
 *
 * <p>
 * This is the Phase 1 seam. Fronts, jet streams, pressure systems and storm cold pools will add further
 * temperature/humidity/pressure terms without changing the point-sample API used by storms and truth.
 * </p>
 */
public final class ClimateProvider {

    private final ClimateSource source;
    private final ClimateConfig config;
    private final SeasonClock seasonClock;

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock) {
        if (source == null) throw new IllegalArgumentException("source");
        if (config == null) throw new IllegalArgumentException("config");
        if (seasonClock == null) throw new IllegalArgumentException("seasonClock");
        this.source = source;
        this.config = config;
        this.seasonClock = seasonClock;
    }

    public ClimateSample sample(double x, double z, long worldTimeTicks) {
        BiomeClimate base = source.sample(x, z);
        double baseCelsius = config.celsiusFromNormalized(base.normalizedTemperature);
        double temperature = baseCelsius + config.elevationOffsetCelsius(base.elevationMeters)
            + config.diurnalOffsetCelsius(dayFraction(worldTimeTicks))
            + seasonClock.temperatureOffsetCelsius(worldTimeTicks, config.seasonAmplitudeCelsius());
        double normalized = config.normalizedFromCelsius(temperature);
        return new ClimateSample(temperature, normalized, base.relativeHumidity, base.elevationMeters);
    }

    public ClimateConfig config() {
        return config;
    }

    public SeasonClock seasonClock() {
        return seasonClock;
    }

    public static double dayFraction(long worldTimeTicks) {
        double fraction = (worldTimeTicks % (long) ClimateConfig.WORLD_TICKS_PER_DAY)
            / ClimateConfig.WORLD_TICKS_PER_DAY;
        return fraction < 0.0D ? fraction + 1.0D : fraction;
    }
}
