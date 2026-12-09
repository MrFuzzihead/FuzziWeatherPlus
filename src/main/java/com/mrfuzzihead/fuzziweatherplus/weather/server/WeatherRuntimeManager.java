package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Owns one prototype runtime per server dimension and exposes its field to WeatherTruth. */
public final class WeatherRuntimeManager {

    public static final WeatherRuntimeManager INSTANCE = new WeatherRuntimeManager();

    private final Map<Integer, ServerWeatherRuntime> runtimes = new HashMap<Integer, ServerWeatherRuntime>();

    private WeatherRuntimeManager() {}

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!Config.enableSimulationRuntime || !Config.isLocalizedWeatherEnabled()) return;
        World world = event.world;
        if (world == null || world.isRemote || !(world instanceof WorldServer)) return;
        if (DebugWeather.isActive(world)) return;

        ServerWeatherRuntime runtime = runtimeFor((WorldServer) world);
        if (runtime != null) runtime.tick();
    }

    private ServerWeatherRuntime runtimeFor(WorldServer world) {
        Integer dimension = world.provider.dimensionId;
        ServerWeatherRuntime runtime = runtimes.get(dimension);
        if (runtime == null) {
            runtime = new ServerWeatherRuntime(world);
            runtimes.put(dimension, runtime);
        }
        return runtime;
    }

    public static ServerWeatherRuntime runtime(World world) {
        if (world == null || world.isRemote) return null;
        return INSTANCE.runtimes.get(world.provider.dimensionId);
    }

    public static boolean isActive(World world) {
        if (!Config.enableSimulationRuntime || !Config.isLocalizedWeatherEnabled()) return false;
        if (DebugWeather.isActive(world)) return false;
        ServerWeatherRuntime runtime = runtime(world);
        return runtime != null && runtime.hasActiveWeather();
    }

    public static float intensityAt(World world, double x, double z) {
        ServerWeatherRuntime runtime = runtime(world);
        return runtime == null ? 0.0F : runtime.intensityAt(x, z);
    }

    public static void stopAll() {
        for (ServerWeatherRuntime runtime : INSTANCE.runtimes.values()) {
            runtime.shutdown();
        }
        INSTANCE.runtimes.clear();
    }
}
