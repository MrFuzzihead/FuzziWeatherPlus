package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Small barometer HUD. It is intentionally sparse and auto-hides when no storm is in awareness range. Observed
 * warning/hazard banners are drawn independently of the barometer so they remain visible when it is unpinned, while
 * no storms are active, or while a warning outlives a storm snapshot.
 */
@SideOnly(Side.CLIENT)
public final class WeatherHudRenderer {

    public static final WeatherHudRenderer INSTANCE = new WeatherHudRenderer();

    private static final int MAX_WARNING_LINES = 4;
    private static final int WARNING_MARGIN = 4;
    private static final int LINE_HEIGHT = 10;

    private WeatherHudRenderer() {}

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
        renderBarometer(mc);
        renderWarnings(mc, event);
    }

    private static void renderBarometer(Minecraft mc) {
        if (!ClientWeatherState.isBarometerPinned()) return;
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

    private static void renderWarnings(Minecraft mc, RenderGameOverlayEvent.Post event) {
        List<WarningAlert> warnings = ClientWeatherState.activeWarnings(mc.theWorld);
        if (warnings.isEmpty()) return;
        int screenWidth = event.resolution == null ? 320 : event.resolution.getScaledWidth();
        int screenHeight = event.resolution == null ? 240 : event.resolution.getScaledHeight();
        int maxTextWidth = Math.max(60, screenWidth - 2 * WARNING_MARGIN);
        int y = WARNING_MARGIN;
        drawRightAligned(mc, "WARNINGS " + warnings.size(), screenWidth, screenHeight, y, 0xFFD27A, maxTextWidth);
        y += 11;
        double now = ClientWeatherState.warningTimeSeconds();
        int shown = Math.min(MAX_WARNING_LINES, warnings.size());
        for (int i = 0; i < shown; i++) {
            if (y > screenHeight - LINE_HEIGHT) break;
            WarningAlert warning = warnings.get(i);
            drawRightAligned(
                mc,
                warningLine(warning, now),
                screenWidth,
                screenHeight,
                y,
                severityColor(warning.severity),
                maxTextWidth);
            y += LINE_HEIGHT;
        }
    }

    private static void drawRightAligned(Minecraft mc, String text, int screenWidth, int screenHeight, int y, int color,
        int maxTextWidth) {
        String fitted = mc.fontRenderer.trimStringToWidth(text, maxTextWidth);
        int x = screenWidth - WARNING_MARGIN - mc.fontRenderer.getStringWidth(fitted);
        if (x < 2) x = 2;
        int clampedY = Math.max(2, Math.min(y, Math.max(2, screenHeight - LINE_HEIGHT)));
        mc.fontRenderer.drawStringWithShadow(fitted, x, clampedY, color);
    }

    private static String warningLine(WarningAlert warning, double nowSeconds) {
        double remainingSeconds = Math.max(0.0D, warning.expiresAtSeconds - nowSeconds);
        String base = String.format(
            Locale.ROOT,
            "%s %s %s %d%% %.0fs",
            warning.type.name(),
            warning.severity.name(),
            warning.state.name(),
            Math.round(warning.confidence01 * 100.0D),
            remainingSeconds);
        String summary = warning.summary == null ? "" : warning.summary.trim();
        if (summary.isEmpty()) return base;
        return base + " - " + summary;
    }

    private static int severityColor(HazardSeverity severity) {
        if (severity == null) return 0xCCCCCC;
        switch (severity) {
            case EXTREME:
                return 0xFF55FF;
            case SEVERE:
                return 0xFF5555;
            case MODERATE:
                return 0xFFAA00;
            case MINOR:
                return 0xFFFF55;
            case NONE:
            default:
                return 0xCCCCCC;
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
