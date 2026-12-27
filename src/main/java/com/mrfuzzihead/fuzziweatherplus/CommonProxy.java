package com.mrfuzzihead.fuzziweatherplus;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.mrfuzzihead.fuzziweatherplus.api.WindSample;
import com.mrfuzzihead.fuzziweatherplus.command.CommandFuzziWeather;
import com.mrfuzzihead.fuzziweatherplus.network.MessageDebugWeather;
import com.mrfuzzihead.fuzziweatherplus.network.MessageExposureSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageGridSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageTornadoSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWarningSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherContent;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ExposureBreakSpeedHandler;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.PlayerExposureManager;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.SnowAccumulationService;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

public class CommonProxy {

    public static SimpleNetworkWrapper NETWORK;

    public void preInit(FMLPreInitializationEvent event) {
        Config.synchronizeConfiguration(event.getSuggestedConfigurationFile());
        WeatherContent.register();

        NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel(FuzziWeatherPlus.MODID);
        NETWORK.registerMessage(MessageDebugWeather.Handler.class, MessageDebugWeather.class, 0, Side.CLIENT);
        NETWORK.registerMessage(MessageWeatherSync.Handler.class, MessageWeatherSync.class, 1, Side.CLIENT);
        NETWORK.registerMessage(MessageExposureSync.Handler.class, MessageExposureSync.class, 2, Side.CLIENT);
        NETWORK.registerMessage(MessageTornadoSync.Handler.class, MessageTornadoSync.class, 3, Side.CLIENT);
        NETWORK.registerMessage(MessageWarningSync.Handler.class, MessageWarningSync.class, 4, Side.CLIENT);
        NETWORK.registerMessage(MessageGridSync.Handler.class, MessageGridSync.class, 5, Side.CLIENT);

        FuzziWeatherPlus.LOG.info(
            "FuzziWeatherPlus {} — localized={} runtime={} ownership={} projection={} writer={}",
            Tags.VERSION,
            Config.isLocalizedWeatherEnabled(),
            Config.enableSimulationRuntime,
            Config.ownership,
            Config.globalProjection,
            Config.writerMode);
    }

    public void init(FMLInitializationEvent event) {
        // Server world tick for the development-only localized weather probe. The handler is a no-op
        // on the client and when no debug blob is active.
        FMLCommonHandler.instance()
            .bus()
            .register(DebugWeather.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(WeatherRuntimeManager.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(PlayerExposureManager.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(SnowAccumulationService.INSTANCE);
        MinecraftForge.EVENT_BUS.register(new ExposureBreakSpeedHandler());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandFuzziWeather());
    }

    public void toggleBarometerHud() {}

    public WeatherForecast getWeatherForecastAt(World world, double x, double z) {
        return null;
    }

    public void serverStopping(FMLServerStoppingEvent event) {
        // Restore the vanilla weather state before the world saves, so stopping the server while the
        // debug probe is active cannot persist a fake storm.
        DebugWeather.stopAll();
        WeatherRuntimeManager.stopAll();
        PlayerExposureManager.shutdown();
        SnowAccumulationService.clearTracking();
    }

    /**
     * Client-only packet application. The common proxy ignores it; {@link ClientProxy} schedules the
     * message onto the client thread.
     */
    public void handleDebugWeather(MessageDebugWeather message) {}

    /** Client-only production snapshot application. */
    public void handleWeatherSync(MessageWeatherSync message) {}

    /** Client-only tornado snapshot application. */
    public void handleTornadoSync(MessageTornadoSync message) {}

    /** Client-only per-player exposure application. */
    public void handleExposureSync(MessageExposureSync message) {}

    /** Client-only observed warning/hazard snapshot application. */
    public void handleWarningSync(MessageWarningSync message) {}

    public void handleGridSync(MessageGridSync message) {}

    public WindSample getSimulatedWeatherWindAt(World world, double x, double z) {
        return WindSample.zero(false);
    }

    public ExposureReading getClientExposureReading(EntityPlayer player) {
        return null;
    }

    public boolean isSimulatedWeatherActive(World world) {
        return false;
    }

    public float getSimulatedWeatherIntensityAt(World world, double x, double z) {
        return 0.0F;
    }

    public float getSimulatedWeatherThunderStrengthAt(World world, double x, double z) {
        return 0.0F;
    }

    public PrecipitationType getSimulatedWeatherTypeAt(World world, double x, double z) {
        return PrecipitationType.RAIN;
    }

    public boolean isDebugWeatherActive(World world) {
        return DebugWeather.isActive(world);
    }

    public boolean isDebugWeatherPrecipitatingAt(World world, double x, double z) {
        return DebugWeather.isPrecipitatingAt(world, x, z);
    }

    public float getDebugWeatherIntensityAt(World world, double x, double z) {
        return DebugWeather.intensityAt(world, x, z);
    }

    public boolean isDebugWeatherThunderingAt(World world, double x, double z) {
        return DebugWeather.isThunderingAt(world, x, z);
    }

    public float getDebugWeatherThunderStrengthAt(World world, double x, double z) {
        return DebugWeather.thunderStrengthAt(world, x, z);
    }

    public boolean isDebugWeatherSuppressed(World world) {
        return DebugWeather.isSuppressed(world);
    }
}
