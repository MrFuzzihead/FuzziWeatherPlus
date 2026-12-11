package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;

/**
 * Cancels vanilla rain/snow rendering while the debug localized-weather probe is active. The debug renderer then
 * draws rain only in columns where the client mirror has precipitation.
 *
 * <p>
 * This is client-only and is part of the debug seam. The production renderer will use the same ownership pattern:
 * exactly one component owns the downfall frame.
 * </p>
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "renderRainSnow", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$renderRainSnow(float partialTicks, CallbackInfo ci) {
        if (WeatherTruth.isActive(Minecraft.getMinecraft().theWorld)) ci.cancel();
    }

    /** Vanilla still spawns water-splash particles for rain even when our rain renderer is owned. */
    @Inject(method = "addRainParticles", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$addRainParticles(CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return;
        if (WeatherTruth.isSnowingAt(mc.theWorld, mc.thePlayer.posX, mc.thePlayer.posZ)) ci.cancel();
    }
}
