package com.mrfuzzihead.fuzziweatherplus.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Placeholder weather ambience. Vanilla has no dedicated wind loop in 1.7.10, so a low-volume rain ambience is used at
 * a wind-dependent cadence until the final sound pass. This is deliberately simple and disableable.
 */
@SideOnly(Side.CLIENT)
public final class ClientWindAudio {

    public static final ClientWindAudio INSTANCE = new ClientWindAudio();
    private static final int MIN_SPEED_MPS = 4;
    private static final int SOUND_INTERVAL_TICKS = 60;

    private int ticks;

    private ClientWindAudio() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Config.enableWindAudio) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
        if (!ClientWeatherState.isActive(mc.theWorld) && !ClientWeatherState.hasAtmosphere()) return;

        if (++ticks < SOUND_INTERVAL_TICKS) return;
        ticks = 0;
        SyncedAtmosphere.Wind wind = ClientWeatherState.nearestWind(mc.thePlayer.posX, mc.thePlayer.posZ);
        if (wind == null) return;
        double speed = Math.hypot(wind.windXMps, wind.windZMps);
        if (speed < MIN_SPEED_MPS) return;
        float volume = (float) Math.min(0.30D, 0.06D + speed * 0.012D);
        playAtPlayer(mc.thePlayer, volume, speed);
    }

    private static void playAtPlayer(EntityPlayer player, float volume, double speed) {
        try {
            player.worldObj.playSound(
                player.posX,
                player.posY,
                player.posZ,
                "ambient.weather.rain",
                volume,
                (float) (0.55D + Math.min(0.25D, speed * 0.01D)),
                false);
        } catch (Throwable ignored) {
            // Headless or audio-less clients must not fail a render/tick path.
        }
    }
}
