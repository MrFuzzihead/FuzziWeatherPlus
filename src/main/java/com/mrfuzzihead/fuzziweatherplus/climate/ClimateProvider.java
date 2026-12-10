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
    private final WindSource windSource;
    private final FrontSource frontSource;
    private final AirMassSource airMassSource;
    private final PressureSource pressureSource;
    private final HumiditySource humiditySource;

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock) {
        this(source, config, seasonClock, new SinusoidalWindSource());
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource) {
        this(source, config, seasonClock, windSource, null);
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource,
        FrontSource frontSource) {
        this(source, config, seasonClock, windSource, frontSource, null, null);
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource,
        FrontSource frontSource, AirMassSource airMassSource, PressureSource pressureSource) {
        this(source, config, seasonClock, windSource, frontSource, airMassSource, pressureSource, null);
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource,
        FrontSource frontSource, AirMassSource airMassSource, PressureSource pressureSource,
        HumiditySource humiditySource) {
        if (source == null) throw new IllegalArgumentException("source");
        if (config == null) throw new IllegalArgumentException("config");
        if (seasonClock == null) throw new IllegalArgumentException("seasonClock");
        if (windSource == null) throw new IllegalArgumentException("windSource");
        this.source = source;
        this.config = config;
        this.seasonClock = seasonClock;
        this.windSource = windSource;
        this.frontSource = frontSource;
        this.airMassSource = airMassSource;
        this.pressureSource = pressureSource;
        this.humiditySource = humiditySource;
    }

    public ClimateSample sample(double x, double z, long worldTimeTicks) {
        BiomeClimate base = source.sample(x, z);
        double worldSeconds = worldTimeTicks / 20.0D;
        FrontSample front = frontSource == null ? FrontSample.NONE : frontSource.sample(x, z, worldSeconds);
        AirMassSample airMass = airMassSource == null ? AirMassSample.NONE : airMassSource.sample(x, z, worldSeconds);
        double pressureOffset = pressureSource == null ? 0.0D : pressureSource.pressureOffsetHpa(x, z, worldSeconds);
        double baseCelsius = config.celsiusFromNormalized(base.normalizedTemperature);
        double temperature = baseCelsius + config.elevationOffsetCelsius(base.elevationMeters)
            + config.diurnalOffsetCelsius(dayFraction(worldTimeTicks))
            + seasonClock.temperatureOffsetCelsius(worldTimeTicks, config.seasonAmplitudeCelsius())
            + front.temperatureOffsetCelsius
            + airMass.temperatureOffsetCelsius;
        double normalized = config.normalizedFromCelsius(temperature);
        double sourceHumidity = humiditySource == null ? base.relativeHumidity
            : humiditySource.humidityAt(x, z, worldSeconds);
        double humidity = clamp01(sourceHumidity + front.humidityOffset + airMass.humidityOffset);
        double pressure = Temperature.pressureHpaAtElevation(base.elevationMeters, config.seaLevelPressureHpa())
            + front.pressureOffsetHpa
            + airMass.pressureOffsetHpa
            + pressureOffset;
        return new ClimateSample(
            temperature,
            normalized,
            humidity,
            base.elevationMeters,
            Temperature.dewPointCelsius(temperature, humidity),
            pressure,
            windSource.windXMps(x, z, worldSeconds),
            windSource.windZMps(x, z, worldSeconds),
            Humidity.vapourPressureHpa(temperature, humidity),
            Humidity.mixingRatioGPerKg(temperature, humidity, pressure));
    }

    public ClimateConfig config() {
        return config;
    }

    public SeasonClock seasonClock() {
        return seasonClock;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    public static double dayFraction(long worldTimeTicks) {
        double fraction = (worldTimeTicks % (long) ClimateConfig.WORLD_TICKS_PER_DAY)
            / ClimateConfig.WORLD_TICKS_PER_DAY;
        return fraction < 0.0D ? fraction + 1.0D : fraction;
    }
}
