package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Owns one prototype runtime per server dimension and exposes its field to WeatherTruth. */
public final class WeatherRuntimeManager {

    public static final WeatherRuntimeManager INSTANCE = new WeatherRuntimeManager();

    private final Map<Integer, ServerWeatherRuntime> runtimes = new ConcurrentHashMap<Integer, ServerWeatherRuntime>();

    /** Fast path for WeatherTruth: every entity/tile tick asks whether any local field is active. */
    private volatile boolean anyActive;

    private WeatherRuntimeManager() {}

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!Config.enableSimulationRuntime || !Config.isLocalizedWeatherEnabled()) return;
        World world = event.world;
        if (world == null || world.isRemote || !(world instanceof WorldServer)) return;
        if (DebugWeather.isActive(world)) return;

        ServerWeatherRuntime runtime = ensureRuntime((WorldServer) world);
        if (runtime != null) {
            runtime.tick();
            anyActive = computeAnyActive();
        }
    }

    /** Creates or returns the runtime for a dimension. Used by the test commands. */
    public static ServerWeatherRuntime ensureRuntime(WorldServer world) {
        if (world == null || world.isRemote || !Config.enableSimulationRuntime || !Config.isLocalizedWeatherEnabled()) {
            return null;
        }
        return INSTANCE.ensureRuntimeInternal(world);
    }

    private synchronized ServerWeatherRuntime ensureRuntimeInternal(WorldServer world) {
        Integer dimension = world.provider.dimensionId;
        ServerWeatherRuntime runtime = runtimes.get(dimension);
        if (runtime == null) {
            String name = WeatherSavedData.nameForDimension(dimension);
            WeatherSavedData data = (WeatherSavedData) world.mapStorage.loadData(WeatherSavedData.class, name);
            if (data == null) {
                data = new WeatherSavedData(name);
                world.mapStorage.setData(name, data);
            }
            runtime = new ServerWeatherRuntime(world, data);
            runtimes.put(dimension, runtime);
            INSTANCE.anyActive = computeAnyActive();
        }
        return runtime;
    }

    private static boolean computeAnyActive() {
        for (ServerWeatherRuntime runtime : INSTANCE.runtimes.values()) {
            if (runtime != null && runtime.hasActiveWeather()) return true;
        }
        return false;
    }

    public static ServerWeatherRuntime runtime(World world) {
        if (world == null || world.isRemote) return null;
        return INSTANCE.runtimes.get(world.provider.dimensionId);
    }

    public static boolean isActive(World world) {
        if (!Config.enableSimulationRuntime || !Config.isLocalizedWeatherEnabled()) return false;
        if (!INSTANCE.anyActive) return false;
        if (DebugWeather.isActive(world)) return false;
        ServerWeatherRuntime runtime = runtime(world);
        return runtime != null && runtime.hasActiveWeather();
    }

    public static float intensityAt(World world, double x, double z) {
        ServerWeatherRuntime runtime = runtime(world);
        return runtime == null ? 0.0F : runtime.intensityAt(x, z);
    }

    public static PrecipitationType precipitationTypeAt(World world, double x, double z) {
        ServerWeatherRuntime runtime = runtime(world);
        return runtime == null ? PrecipitationType.RAIN : runtime.precipitationTypeAt(x, z);
    }

    public static float thunderStrengthAt(World world, double x, double z) {
        ServerWeatherRuntime runtime = runtime(world);
        return runtime == null ? 0.0F : runtime.thunderStrengthAt(x, z);
    }

    public static WeatherForecast forecastAt(World world, double x, double z) {
        ServerWeatherRuntime runtime = runtime(world);
        return runtime == null ? null : runtime.forecastAt(x, z);
    }

    public static void stopAll() {
        synchronized (INSTANCE) {
            for (ServerWeatherRuntime runtime : INSTANCE.runtimes.values()) {
                runtime.shutdown();
            }
            INSTANCE.runtimes.clear();
            INSTANCE.anyActive = false;
        }
    }
}
