package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Small barometer HUD. It is intentionally sparse and auto-hides when no storm is in awareness range. */
@SideOnly(Side.CLIENT)
public final class WeatherHudRenderer {

    public static final WeatherHudRenderer INSTANCE = new WeatherHudRenderer();

    private WeatherHudRenderer() {}

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        if (!ClientWeatherState.isBarometerPinned()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
        if (!ClientWeatherState.isActive(mc.theWorld)) return;

        SyncedStorm storm = ClientWeatherState
            .nearestStorm(mc.thePlayer.posX, mc.thePlayer.posZ, Config.awarenessRangeBlocks);
        if (storm == null) return;

        StormTrack track = StormTrackFactory.fromSynced(storm);
        WeatherForecast forecast = ForecastEngine.forecast(
            track,
            mc.thePlayer.posX,
            mc.thePlayer.posZ,
            mc.theWorld.getTotalWorldTime() / 20.0D,
            Config.forecastHorizonSeconds);
        String etaText = forecast.etaSeconds == WeatherForecast.UNKNOWN_ETA_SECONDS ? forecast.basis.name()
            : Math.round(forecast.etaSeconds) + "s";
        String hazard = forecast.hazard.name();

        int x = 6;
        int y = 6;
        mc.fontRenderer.drawStringWithShadow("BAROMETER", x, y, 0xFFD27A);
        if (Config.detailedBarometer) {
            mc.fontRenderer.drawStringWithShadow(
                String.format(
                    Locale.ROOT,
                    "%.0f°  %.0fm  ETA %s",
                    forecast.bearingDegrees,
                    forecast.rangeBlocks,
                    etaText),
                x,
                y + 11,
                0xFFFFFF);
            mc.fontRenderer.drawStringWithShadow(
                storm.mode + " " + storm.stage + " " + storm.precipitationType + " " + hazard,
                x,
                y + 22,
                storm.hazard > 0.7F ? 0xFF6B5A : 0xFFFFFF);
        } else {
            String approach = forecast.etaSeconds == 0.0D ? "OVERHEAD"
                : forecast.basis == ForecastBasis.NOWCAST ? "CLOSING" : "DISTANT";
            mc.fontRenderer.drawStringWithShadow(
                String.format(
                    Locale.ROOT,
                    "%s • %s • %s • %s",
                    forecast.precipitationType,
                    hazard,
                    cardinal(forecast.bearingDegrees),
                    rangeBand(forecast.rangeBlocks)),
                x,
                y + 11,
                storm.hazard > 0.7F ? 0xFF6B5A : 0xFFFFFF);
            mc.fontRenderer.drawStringWithShadow(approach, x, y + 22, 0xFFFFFF);
        }
    }

    private static String cardinal(double degrees) {
        String[] cardinal = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
        return cardinal[(int) Math.round(degrees / 45.0D) % 8];
    }

    private static String rangeBand(double meters) {
        if (meters < 300.0D) return "<300m";
        if (meters < 1000.0D) return "~" + Math.round(meters / 100.0D) * 100.0D + "m";
        return "~" + String.format(Locale.ROOT, "%.1fkm", meters / 1000.0D);
    }
}
