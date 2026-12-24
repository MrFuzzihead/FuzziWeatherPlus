package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureEffects;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Small temperature/exposure HUD that auto-hides when the player is dry, warm and unimpeded. */
@SideOnly(Side.CLIENT)
public final class ExposureHudRenderer {

    public static final ExposureHudRenderer INSTANCE = new ExposureHudRenderer();

    private ExposureHudRenderer() {}

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        ExposureConfig config = Config.exposureConfig();
        if (!ClientExposureState.shouldShowHud(config)) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
        ExposureReading reading = ClientExposureState.reading();
        if (reading == null) return;

        int x = 6;
        int y = ClientWeatherState.isBarometerPinned() ? 48 : 6;
        double wetness = reading.getState()
            .getWetness01();
        double chill = reading.getState()
            .getChill01();
        boolean slowed = reading.getMovementPenalty01() > 0.01D || reading.getMiningPenalty01() > 0.01D;
        String temperature = Config.climateConfig()
            .temperatureUnit()
            .format(reading.getEffectiveTemperatureCelsius());
        String line = String.format(
            Locale.ROOT,
            "WET %d%%  CHILL %d%%  %s  %s%s",
            Math.round(wetness * 100.0D),
            Math.round(chill * 100.0D),
            temperature,
            reading.getShelterClass()
                .getLabel(),
            slowed ? "  SLOW" : "");
        mc.fontRenderer.drawStringWithShadow(line, x, y, 0xFFFFFF);

        if (config.isDetailedHud()) {
            String detail = String.format(
                Locale.ROOT,
                "WIND %.1f m/s  SUN %d%%  HEAT %d%%  SHELTER %d%%  MOVE %d%%  MINE %d%%",
                reading.getExposedWindMps(),
                Math.round(reading.getSunDry01() * 100.0D),
                Math.round(reading.getHeatSource01() * 100.0D),
                Math.round(reading.getWindBlock01() * 100.0D),
                Math.round(ExposureEffects.movementScale(reading) * 100.0D),
                Math.round(ExposureEffects.miningScale(reading) * 100.0D));
            mc.fontRenderer.drawStringWithShadow(detail, x, y + 11, 0xCCCCCC);
        }
    }
}
