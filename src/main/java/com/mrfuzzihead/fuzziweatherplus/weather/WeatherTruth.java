package com.mrfuzzihead.fuzziweatherplus.weather;

import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

/**
 * Side-neutral facade over the debug weather field.
 *
 * <p>
 * On the dedicated server this reads {@link DebugWeather}; on the client it reads the synced
 * {@code ClientDebugWeather} mirror. Mixins and optional compat modules use this so they do not need to know
 * which side they are on.
 * </p>
 */
public final class WeatherTruth {

    public static final float PRECIPITATION_THRESHOLD = 0.05F;

    private WeatherTruth() {}

    public static boolean isActive(World world) {
        if (WeatherRuntimeManager.isActive(world)) return true;
        if (FuzziWeatherPlus.proxy != null && FuzziWeatherPlus.proxy.isSimulatedWeatherActive(world)) return true;
        return Config.isLocalizedWeatherEnabled() && FuzziWeatherPlus.proxy != null
            && FuzziWeatherPlus.proxy.isDebugWeatherActive(world);
    }

    public static boolean isPrecipitatingAt(World world, double x, double z) {
        return getIntensityAt(world, x, z) >= PRECIPITATION_THRESHOLD;
    }

    public static PrecipitationType getPrecipitationTypeAt(World world, double x, double z) {
        if (WeatherRuntimeManager.isActive(world)) {
            return WeatherRuntimeManager.precipitationTypeAt(world, x, z);
        }
        if (FuzziWeatherPlus.proxy != null && FuzziWeatherPlus.proxy.isSimulatedWeatherActive(world)) {
            return FuzziWeatherPlus.proxy.getSimulatedWeatherTypeAt(world, x, z);
        }
        return PrecipitationType.RAIN;
    }

    public static boolean isSnowingAt(World world, double x, double z) {
        return getPrecipitationTypeAt(world, x, z) == PrecipitationType.SNOW && isPrecipitatingAt(world, x, z);
    }

    public static float getIntensityAt(World world, double x, double z) {
        if (!Config.isLocalizedWeatherEnabled()) {
            return world == null ? 0.0F : world.rainingStrength;
        }
        if (WeatherRuntimeManager.isActive(world)) {
            return WeatherRuntimeManager.intensityAt(world, x, z);
        }
        if (FuzziWeatherPlus.proxy != null && FuzziWeatherPlus.proxy.isSimulatedWeatherActive(world)) {
            return FuzziWeatherPlus.proxy.getSimulatedWeatherIntensityAt(world, x, z);
        }
        return FuzziWeatherPlus.proxy == null ? 0.0F : FuzziWeatherPlus.proxy.getDebugWeatherIntensityAt(world, x, z);
    }

    public static float getIntensityAtCurrent(World world) {
        return WeatherContext.intensityAtCurrent(world);
    }

    public static boolean isThunderingAt(World world, double x, double z) {
        return getThunderStrengthAt(world, x, z) > 0.0F;
    }

    public static float getThunderStrengthAt(World world, double x, double z) {
        if (!Config.isLocalizedWeatherEnabled()) {
            return world == null ? 0.0F : world.thunderingStrength;
        }
        if (WeatherRuntimeManager.isActive(world)) {
            return WeatherRuntimeManager.thunderStrengthAt(world, x, z);
        }
        if (FuzziWeatherPlus.proxy != null && FuzziWeatherPlus.proxy.isSimulatedWeatherActive(world)) {
            return FuzziWeatherPlus.proxy.getSimulatedWeatherThunderStrengthAt(world, x, z);
        }
        return FuzziWeatherPlus.proxy == null ? 0.0F
            : FuzziWeatherPlus.proxy.getDebugWeatherThunderStrengthAt(world, x, z);
    }

    public static boolean isThunderingAtCurrent(World world) {
        return WeatherContext.isThunderingAtCurrent(world);
    }

    public static float getThunderStrengthAtCurrent(World world) {
        return WeatherContext.thunderStrengthAtCurrent(world);
    }

    public static boolean isSuppressed(World world) {
        return FuzziWeatherPlus.proxy != null && FuzziWeatherPlus.proxy.isDebugWeatherSuppressed(world);
    }
}
