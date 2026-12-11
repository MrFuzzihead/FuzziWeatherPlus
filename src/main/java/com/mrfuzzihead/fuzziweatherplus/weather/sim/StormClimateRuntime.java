package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolFrontSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

/**
 * Pure assembly for the storm/climate feedback loop. It owns one cold-pool field, passes it to both the climate
 * provider and the simulation, and derives a gust-front source from the same pools so outflow can affect later
 * environmental stability and storm initiation.
 */
public final class StormClimateRuntime {

    private final ColdPoolField coldPools;
    private final ClimateProvider climate;
    private final ClimateStormEnvironment environment;
    private final WeatherSimulation simulation;

    public StormClimateRuntime(long seed, SimulationConfig simulationConfig, ClimateConfig climateConfig,
        ClimateSource source, SeasonClock seasonClock, WindSource windSource,
        ClimateStormEnvironment.WorldTimeSupplier worldTime) {
        this(
            seed,
            simulationConfig,
            climateConfig,
            source,
            seasonClock,
            windSource,
            ClimateMode.SIMULATION,
            ClimateTuning.defaults(),
            worldTime);
    }

    public StormClimateRuntime(long seed, SimulationConfig simulationConfig, ClimateConfig climateConfig,
        ClimateSource source, SeasonClock seasonClock, WindSource windSource, ClimateMode mode, ClimateTuning tuning,
        ClimateStormEnvironment.WorldTimeSupplier worldTime) {
        if (simulationConfig == null) throw new IllegalArgumentException("simulationConfig");
        if (climateConfig == null) throw new IllegalArgumentException("climateConfig");
        if (source == null) throw new IllegalArgumentException("source");
        if (seasonClock == null) throw new IllegalArgumentException("seasonClock");
        if (windSource == null) throw new IllegalArgumentException("windSource");
        if (tuning == null) throw new IllegalArgumentException("tuning");
        if (worldTime == null) throw new IllegalArgumentException("worldTime");

        this.coldPools = new ColdPoolField();
        this.climate = new ClimateProvider(
            source,
            climateConfig,
            seasonClock,
            windSource,
            new ColdPoolFrontSource(coldPools, tuning.front),
            null,
            null,
            null,
            mode,
            coldPools);
        this.environment = new ClimateStormEnvironment(climate, windSource, worldTime);
        this.simulation = new WeatherSimulation(seed, simulationConfig, environment, tuning.storm, coldPools);
    }

    public ColdPoolField coldPools() {
        return coldPools;
    }

    public ClimateProvider climate() {
        return climate;
    }

    public StormEnvironment environment() {
        return environment;
    }

    public WeatherSimulation simulation() {
        return simulation;
    }

    public ClimateSample sample(double x, double z, long worldTimeTicks) {
        return climate.sample(x, z, worldTimeTicks);
    }

    /** Adds a debug/test pool without creating a storm. */
    public ColdPool addColdPool(long stormId, double x, double z, double radiusMeters, double temperatureOffsetCelsius,
        double humidityOffset, double pressureOffsetHpa) {
        ColdPool pool = new ColdPool(
            stormId,
            x,
            z,
            radiusMeters,
            temperatureOffsetCelsius,
            humidityOffset,
            pressureOffsetHpa,
            0.0D,
            0.0D);
        coldPools.add(pool);
        return pool;
    }
}
