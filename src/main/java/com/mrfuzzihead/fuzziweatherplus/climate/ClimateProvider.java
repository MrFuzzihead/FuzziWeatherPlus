package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Minecraft-independent climate composition: biome baseline + elevation + time-of-day + season.
 *
 * <p>
 * {@link ClimateMode#SIMPLE} keeps the original Phase 1 behavior. {@link ClimateMode#SIMULATION} adds fronts,
 * air masses, pressure systems, a moving humidity source and the derived humidity/instability fields. An optional
 * {@link BoundaryLayer} applies surface heating, friction and elevation exposure after those anomalies.
 * </p>
 */
public final class ClimateProvider {

    private final ClimateSource source;
    private final ClimateConfig config;
    private final SeasonClock seasonClock;
    private final SeasonService seasonService;
    private final SeasonTracker seasonTracker;
    private final WindSource windSource;
    private final FrontSource frontSource;
    private final AirMassSource airMassSource;
    private final PressureSource pressureSource;
    private final HumiditySource humiditySource;
    private final AirMassSource stormOutflowSource;
    private final ClimateMode mode;
    private final BoundaryLayer boundaryLayer;

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock) {
        this(source, config, seasonClock, new SinusoidalWindSource());
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource) {
        this(source, config, seasonClock, windSource, null);
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, ClimateMode mode) {
        this(source, config, seasonClock, new SinusoidalWindSource(), null, null, null, null, mode, null);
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
        this(
            source,
            config,
            seasonClock,
            windSource,
            frontSource,
            airMassSource,
            pressureSource,
            humiditySource,
            ClimateMode.SIMULATION);
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource,
        FrontSource frontSource, AirMassSource airMassSource, PressureSource pressureSource,
        HumiditySource humiditySource, ClimateMode mode) {
        this(
            source,
            config,
            seasonClock,
            windSource,
            frontSource,
            airMassSource,
            pressureSource,
            humiditySource,
            mode,
            null);
    }

    /**
     * @param stormOutflowSource optional storm cold-pool field. It is applied only in SIMULATION mode, after the
     *                           synoptic fronts and air masses, so storm outflow can cool and stabilize its own
     *                           environment.
     */
    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource,
        FrontSource frontSource, AirMassSource airMassSource, PressureSource pressureSource,
        HumiditySource humiditySource, ClimateMode mode, AirMassSource stormOutflowSource) {
        this(
            source,
            config,
            seasonClock,
            windSource,
            frontSource,
            airMassSource,
            pressureSource,
            humiditySource,
            mode,
            stormOutflowSource,
            BoundaryLayer.none());
    }

    public ClimateProvider(ClimateSource source, ClimateConfig config, SeasonClock seasonClock, WindSource windSource,
        FrontSource frontSource, AirMassSource airMassSource, PressureSource pressureSource,
        HumiditySource humiditySource, ClimateMode mode, AirMassSource stormOutflowSource,
        BoundaryLayer boundaryLayer) {
        if (source == null) throw new IllegalArgumentException("source");
        if (config == null) throw new IllegalArgumentException("config");
        if (seasonClock == null) throw new IllegalArgumentException("seasonClock");
        if (windSource == null) throw new IllegalArgumentException("windSource");
        this.source = source;
        this.config = config;
        this.seasonClock = seasonClock;
        this.seasonService = new SeasonService(
            seasonClock,
            config.seasonAmplitudeCelsius(),
            config.seasonHumidityAmplitude(),
            config.southernHemisphere());
        this.seasonTracker = SeasonTracker.from(seasonClock, config);
        this.windSource = windSource;
        this.frontSource = frontSource;
        this.airMassSource = airMassSource;
        this.pressureSource = pressureSource;
        this.humiditySource = humiditySource;
        this.stormOutflowSource = stormOutflowSource;
        this.boundaryLayer = boundaryLayer == null ? BoundaryLayer.none() : boundaryLayer;
        this.mode = mode == null ? ClimateMode.SIMULATION : mode;
    }

    public ClimateSample sample(double x, double z, long worldTimeTicks) {
        BiomeClimate base = source.sample(x, z);
        double worldSeconds = worldTimeTicks / 20.0D;
        SeasonSample season = seasonService.sample(worldTimeTicks);
        double baseCelsius = config.celsiusFromNormalized(base.normalizedTemperature);
        double temperature = baseCelsius + config.elevationOffsetCelsius(base.elevationMeters)
            + config.diurnalOffsetCelsius(dayFraction(worldTimeTicks))
            + season.temperatureOffsetCelsius;
        double humidity = clamp01(base.relativeHumidity + season.humidityOffset);
        double pressure = Temperature.pressureHpaAtElevation(base.elevationMeters, config.seaLevelPressureHpa());
        double lift = 0.0D;
        double frontWindX = 0.0D;
        double frontWindZ = 0.0D;

        if (mode == ClimateMode.SIMULATION) {
            FrontSample front = frontSource == null ? FrontSample.NONE : frontSource.sample(x, z, worldSeconds);
            lift = front.lift01;
            frontWindX = front.windXMps;
            frontWindZ = front.windZMps;
            AirMassSample airMass = airMassSource == null ? AirMassSample.NONE
                : airMassSource.sample(x, z, worldSeconds);
            AirMassSample outflow = stormOutflowSource == null ? AirMassSample.NONE
                : stormOutflowSource.sample(x, z, worldSeconds);
            double pressureOffset = pressureSource == null ? 0.0D
                : pressureSource.pressureOffsetHpa(x, z, worldSeconds);
            temperature += front.temperatureOffsetCelsius + airMass.temperatureOffsetCelsius
                + outflow.temperatureOffsetCelsius;
            double sourceHumidity = humiditySource == null ? base.relativeHumidity
                : humiditySource.humidityAt(x, z, worldSeconds);
            humidity = clamp01(sourceHumidity + front.humidityOffset + airMass.humidityOffset + outflow.humidityOffset);
            pressure += front.pressureOffsetHpa + airMass.pressureOffsetHpa
                + pressureOffset
                + outflow.pressureOffsetHpa;
        }

        double windX = windSource.windXMps(x, z, worldSeconds) + frontWindX;
        double windZ = windSource.windZMps(x, z, worldSeconds) + frontWindZ;
        BoundaryLayerSample boundary = boundaryLayer
            .sample(temperature, humidity, windX, windZ, dayFraction(worldTimeTicks), base.elevationMeters);
        temperature = boundary.temperatureCelsius;
        humidity = boundary.relativeHumidity;
        windX = boundary.windXMps;
        windZ = boundary.windZMps;

        double normalized = config.normalizedFromCelsius(temperature);
        return new ClimateSample(
            temperature,
            normalized,
            humidity,
            base.elevationMeters,
            Temperature.dewPointCelsius(temperature, humidity),
            pressure,
            windX,
            windZ,
            Humidity.vapourPressureHpa(temperature, humidity),
            Humidity.mixingRatioGPerKg(temperature, humidity, pressure),
            lift);
    }

    public ClimateMode mode() {
        return mode;
    }

    public ClimateConfig config() {
        return config;
    }

    public SeasonClock seasonClock() {
        return seasonClock;
    }

    public SeasonService seasonService() {
        return seasonService;
    }

    public SeasonTracker seasonTracker() {
        return seasonTracker;
    }

    public SeasonTracker.SeasonState seasonState(long worldTimeTicks) {
        return seasonTracker.sample(worldTimeTicks);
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
