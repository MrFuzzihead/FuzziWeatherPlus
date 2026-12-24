package com.mrfuzzihead.fuzziweatherplus.api;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureInput;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureModel;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.PlayerExposureManager;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.WorldShelterSampler;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;

/**
 * Public weather query API.
 *
 * <p>
 * This is the supported way for other mods to ask a positional question. It works on both sides and does not
 * expose the debug implementation. When the localized system is disabled or deferred, queries fall back to the
 * global/vanilla state.
 * </p>
 */
public final class WeatherAPI {

    /** Below this intensity the sample is considered precipitation. */
    public static final float PRECIPITATION_THRESHOLD = WeatherTruth.PRECIPITATION_THRESHOLD;

    private WeatherAPI() {}

    public static boolean isLocalizedWeatherEnabled() {
        return Config.isLocalizedWeatherEnabled();
    }

    public static WeatherSample sample(World world, double x, double y, double z) {
        if (world == null) {
            return new WeatherSample(false, false, 0.0F, 0.0F, false);
        }

        float rainStrength = WeatherTruth.getIntensityAt(world, x, z);
        float thunderStrength = WeatherTruth.getThunderStrengthAt(world, x, z);
        return new WeatherSample(
            rainStrength >= PRECIPITATION_THRESHOLD,
            thunderStrength >= 1.0F,
            rainStrength,
            thunderStrength,
            Config.isLocalizedWeatherEnabled() && WeatherTruth.isActive(world));
    }

    public static WeatherForecast forecastAt(World world, double x, double z) {
        if (world == null) {
            return ForecastEngine.forecast(null, x, z, 0.0D, 0.0D);
        }
        WeatherForecast forecast = WeatherRuntimeManager.forecastAt(world, x, z);
        if (forecast != null) return forecast;
        if (FuzziWeatherPlus.proxy != null) {
            forecast = FuzziWeatherPlus.proxy.getWeatherForecastAt(world, x, z);
            if (forecast != null) return forecast;
        }
        return ForecastEngine.forecast(null, x, z, 0.0D, 0.0D);
    }

    public static boolean isRainingAt(World world, double x, double z) {
        return WeatherTruth.isPrecipitatingAt(world, x, z);
    }

    public static float getRainStrengthAt(World world, double x, double z) {
        return WeatherTruth.getIntensityAt(world, x, z);
    }

    public static boolean isThunderingAt(World world, double x, double z) {
        return WeatherTruth.isThunderingAt(world, x, z);
    }

    public static float getThunderStrengthAt(World world, double x, double z) {
        return WeatherTruth.getThunderStrengthAt(world, x, z);
    }

    /** Samples the public wind at a position. Returns a zero non-localized sample when unavailable. */
    public static WindSample sampleWind(World world, double x, double y, double z) {
        if (world == null) return WindSample.zero(false);
        if (world.isRemote) {
            return FuzziWeatherPlus.proxy == null ? WindSample.zero(false)
                : FuzziWeatherPlus.proxy.getSimulatedWeatherWindAt(world, x, z);
        }
        try {
            ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
            if (runtime != null) {
                ClimateSample climate = runtime.climateAt(x, z);
                if (climate != null) {
                    return WindSample.of(climate.windXMps, climate.windZMps, true);
                }
            }
        } catch (RuntimeException ignored) {
            // During world teardown or on an unloaded chunk, fall back to the neutral sample.
        }
        return WindSample.zero(false);
    }

    /** Queries real-world roof/heat shelter at a position. Safe on both sides when chunks are loaded. */
    public static ShelterSample sampleShelter(World world, double x, double y, double z) {
        if (world == null) return ShelterSample.open();
        try {
            return WorldShelterSampler.sample(world, x, y, z, Config.exposureConfig());
        } catch (RuntimeException ignored) {
            return ShelterSample.open();
        }
    }

    /** Returns the latest authoritative exposure reading for a player, or a neutral reading if untracked. */
    public static ExposureReading getExposure(World world, EntityPlayer player) {
        ExposureConfig config = Config.exposureConfig();
        if (player == null) return ExposureReading.neutral(config);
        ExposureReading reading = null;
        if (world != null && world.isRemote) {
            reading = FuzziWeatherPlus.proxy == null ? null : FuzziWeatherPlus.proxy.getClientExposureReading(player);
        } else {
            reading = PlayerExposureManager.getReading(player);
        }
        return reading == null ? ExposureReading.neutral(config) : reading;
    }

    /**
     * Instantaneous zero-history exposure preview at a position. This is an environmental query and does not
     * substitute for the per-player persistent state.
     */
    public static ExposureReading sampleExposure(World world, double x, double y, double z) {
        ExposureConfig config = Config.exposureConfig();
        if (world == null) return ExposureReading.neutral(config);
        float intensity = WeatherTruth.getIntensityAt(world, x, z);
        if (!Float.isFinite(intensity) || intensity < PRECIPITATION_THRESHOLD) intensity = 0.0F;
        double temperature = 15.0D;
        try {
            ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
            if (runtime != null) {
                ClimateSample climate = runtime.climateAt(x, z);
                if (climate != null) temperature = climate.temperatureCelsius;
            } else {
                BiomeGenBase biome = world.getBiomeGenForCoords((int) Math.floor(x), (int) Math.floor(z));
                if (biome != null) {
                    double normalized = Math.max(0.0D, Math.min(1.0D, biome.temperature));
                    temperature = Config.climateMinTemperatureCelsius
                        + normalized * (Config.climateMaxTemperatureCelsius - Config.climateMinTemperatureCelsius);
                }
            }
        } catch (RuntimeException ignored) {
            temperature = 15.0D;
        }
        WindSample wind = sampleWind(world, x, y, z);
        ShelterSample shelter = sampleShelter(world, x, y, z);
        ExposureInput input = ExposureInput.of(
            temperature,
            wind.speedMps,
            intensity,
            WeatherTruth.getPrecipitationTypeAt(world, x, z),
            shelter,
            WorldShelterSampler.daylight01(world));
        return ExposureModel.preview(input, config);
    }
}
