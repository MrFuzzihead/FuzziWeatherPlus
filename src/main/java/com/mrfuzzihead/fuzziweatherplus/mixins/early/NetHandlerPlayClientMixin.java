package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.network.play.server.S2CPacketSpawnGlobalEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla renders lightning-bolt entities only within ~64 blocks (default renderDistanceWeight = 1). Localized
 * storms can place cloud-to-ground strikes anywhere in a storm radius beyond that while custom channel rendering is
 * suppressed for nearby vanilla bolts, leaving distant CG strikes visible only as sky flashes. Extend the client
 * render distance of vanilla lightning bolts to 512 blocks so spawned CG bolts remain visually readable.
 */
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerPlayClientMixin {

    private static final double FUZZIWEATHERPLUS_LIGHTNING_RENDER_DISTANCE_WEIGHT = 8.0D;

    @Inject(method = "handleSpawnGlobalEntity", at = @At("TAIL"), require = 1)
    private void fuzziWeatherPlus$extendLightningRenderRange(S2CPacketSpawnGlobalEntity packet, CallbackInfo ci) {
        WorldClient world = Minecraft.getMinecraft().theWorld;
        if (world == null || world.weatherEffects == null) return;
        for (Entity entity : world.weatherEffects) {
            if (entity instanceof EntityLightningBolt) {
                entity.renderDistanceWeight = FUZZIWEATHERPLUS_LIGHTNING_RENDER_DISTANCE_WEIGHT;
            }
        }
    }
}
