package com.mrfuzzihead.fuzziweatherplus.weather.exposure.server;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureEffects;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Applies the mild chilled mining penalty through the standard BreakSpeed event. */
public final class ExposureBreakSpeedHandler {

    public static boolean canReceiveMiningPenalty(EntityPlayer player) {
        return player != null && player.capabilities != null
            && !player.isDead
            && !player.capabilities.isCreativeMode
            && !player.capabilities.disableDamage;
    }

    @SubscribeEvent
    public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event == null || event.entityPlayer == null || event.entityPlayer.worldObj == null) return;
        EntityPlayer player = event.entityPlayer;
        if (!canReceiveMiningPenalty(player)) return;
        ExposureReading reading = player.worldObj.isRemote ? FuzziWeatherPlus.proxy.getClientExposureReading(player)
            : PlayerExposureManager.getReading(player);
        if (reading == null) return;
        double scale = ExposureEffects.miningScale(reading);
        if (!Double.isFinite(scale) || scale >= 1.0D) return;
        event.newSpeed *= (float) Math.max(0.05D, scale);
    }
}
