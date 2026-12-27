package com.mrfuzzihead.fuzziweatherplus;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.mrfuzzihead.fuzziweatherplus.api.WindSample;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientDebugWeather;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientExposureEffectHandler;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientExposureState;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientGridState;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientTornadoState;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientWeatherState;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientWindAudio;
import com.mrfuzzihead.fuzziweatherplus.client.weather.DebugWeatherRenderer;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ExposureHudRenderer;
import com.mrfuzzihead.fuzziweatherplus.client.weather.WeatherHudRenderer;
import com.mrfuzzihead.fuzziweatherplus.client.weather.WeatherRenderer;
import com.mrfuzzihead.fuzziweatherplus.network.MessageDebugWeather;
import com.mrfuzzihead.fuzziweatherplus.network.MessageExposureSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageGridSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageTornadoSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWarningSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        MinecraftForge.EVENT_BUS.register(DebugWeatherRenderer.INSTANCE);
        MinecraftForge.EVENT_BUS.register(WeatherRenderer.INSTANCE);
        MinecraftForge.EVENT_BUS.register(WeatherHudRenderer.INSTANCE);
        MinecraftForge.EVENT_BUS.register(ExposureHudRenderer.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(ClientWeatherState.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(WeatherRenderer.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(ClientTornadoState.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(ClientWindAudio.INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(ClientExposureEffectHandler.INSTANCE);
    }

    @Override
    public void toggleBarometerHud() {
        ClientWeatherState.toggleBarometer();
    }

    @Override
    public WeatherForecast getWeatherForecastAt(World world, double x, double z) {
        if (world == null) return null;
        SyncedStorm storm = ClientWeatherState.nearestStorm(x, z, Config.awarenessRangeBlocks);
        if (storm == null) return null;
        return ForecastEngine.forecast(
            StormTrackFactory.fromSynced(storm),
            x,
            z,
            world.getTotalWorldTime() / 20.0D,
            Config.forecastHorizonSeconds);
    }

    @Override
    public boolean isDebugWeatherActive(World world) {
        return ClientDebugWeather.isActive(world);
    }

    @Override
    public boolean isDebugWeatherPrecipitatingAt(World world, double x, double z) {
        return ClientDebugWeather.intensityAt(world, x, z) >= ClientDebugWeather.PRECIPITATION_THRESHOLD;
    }

    @Override
    public float getDebugWeatherIntensityAt(World world, double x, double z) {
        return ClientDebugWeather.intensityAt(world, x, z);
    }

    @Override
    public boolean isDebugWeatherThunderingAt(World world, double x, double z) {
        return ClientDebugWeather.isThunderingAt(world, x, z);
    }

    @Override
    public float getDebugWeatherThunderStrengthAt(World world, double x, double z) {
        return ClientDebugWeather.thunderStrengthAt(world, x, z);
    }

    @Override
    public boolean isDebugWeatherSuppressed(World world) {
        return false;
    }

    @Override
    public boolean isSimulatedWeatherActive(World world) {
        return ClientWeatherState.isActive(world);
    }

    @Override
    public float getSimulatedWeatherIntensityAt(World world, double x, double z) {
        return ClientWeatherState.intensityAt(world, x, z);
    }

    @Override
    public float getSimulatedWeatherThunderStrengthAt(World world, double x, double z) {
        return world == null ? 0.0F : ClientWeatherState.thunderStrengthAt(world.provider.dimensionId, x, z);
    }

    @Override
    public PrecipitationType getSimulatedWeatherTypeAt(World world, double x, double z) {
        return ClientWeatherState.typeAt(world, x, z);
    }

    @Override
    public void handleWeatherSync(final MessageWeatherSync message) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                ClientWeatherState.handle(message);
            }
        });
    }

    @Override
    public void handleTornadoSync(final MessageTornadoSync message) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                ClientTornadoState.handle(message);
            }
        });
    }

    @Override
    public void handleGridSync(final MessageGridSync message) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                ClientGridState.handle(message);
            }
        });
    }

    @Override
    public void handleExposureSync(final MessageExposureSync message) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                ClientExposureState.handle(message);
            }
        });
    }

    @Override
    public void handleWarningSync(final MessageWarningSync message) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                ClientWeatherState.handle(message);
            }
        });
    }

    @Override
    public WindSample getSimulatedWeatherWindAt(World world, double x, double z) {
        if (world == null || !ClientWeatherState.isActive(world)) return WindSample.zero(false);
        com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere.Wind wind = ClientWeatherState.nearestWind(x, z);
        if (wind == null) return WindSample.zero(false);
        return WindSample.of(wind.windXMps, wind.windZMps, true);
    }

    @Override
    public ExposureReading getClientExposureReading(EntityPlayer player) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || player == null || player != mc.thePlayer) return null;
        return ClientExposureState.hasData() ? ClientExposureState.reading() : null;
    }

    @Override
    public void handleDebugWeather(final MessageDebugWeather message) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                ClientDebugWeather.handle(message);
            }
        });
    }
}
