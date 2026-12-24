package com.mrfuzzihead.fuzziweatherplus.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.entity.player.EntityPlayer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ExposureEffectApplier;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Mirrors the server's mild movement modifier on the local player for responsive client prediction. */
@SideOnly(Side.CLIENT)
public final class ClientExposureEffectHandler {

    public static final ClientExposureEffectHandler INSTANCE = new ClientExposureEffectHandler();
    private EntityPlayer lastPlayer;

    private ClientExposureEffectHandler() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) {
            removeLast();
            return;
        }
        EntityClientPlayerMP player = mc.thePlayer;
        lastPlayer = player;
        if (!Config.enableExposure || !Config.isLocalizedWeatherEnabled()) {
            ExposureEffectApplier.removeMovement(player);
            return;
        }
        if (ClientExposureState.dimension() != Integer.MIN_VALUE
            && ClientExposureState.dimension() != mc.theWorld.provider.dimensionId) {
            ClientExposureState.clear();
        }
        ExposureReading reading = ClientExposureState.reading();
        boolean allowed = reading != null && ClientExposureState.hasData()
            && ClientExposureState.effectsEnabled()
            && !player.isDead
            && !player.capabilities.isCreativeMode
            && !player.capabilities.disableDamage;
        ExposureEffectApplier.applyMovement(player, allowed ? reading.getMovementPenalty01() : 0.0D);
    }

    public static void clearLocalPlayer() {
        INSTANCE.removeLast();
    }

    private void removeLast() {
        if (lastPlayer != null) {
            ExposureEffectApplier.removeMovement(lastPlayer);
            lastPlayer = null;
        }
    }
}
