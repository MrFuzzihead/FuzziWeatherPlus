package com.mrfuzzihead.fuzziweatherplus.api;

import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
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
}
