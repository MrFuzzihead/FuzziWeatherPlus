package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.world.storage.WorldInfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;

/**
 * Intercepts global weather writes so commands, scripts, weather totems and other mods are translated into the
 * localized weather field instead of fighting it.
 */
@Mixin(WorldInfo.class)
public abstract class WorldInfoMixin {

    @Inject(method = "setRaining", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$setRaining(boolean raining, CallbackInfo ci) {
        if (WeatherWriteBridge.handleSetRaining((WorldInfo) (Object) this, raining)) ci.cancel();
    }

    @Inject(method = "setThundering", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$setThundering(boolean thundering, CallbackInfo ci) {
        if (WeatherWriteBridge.handleSetThundering((WorldInfo) (Object) this, thundering)) ci.cancel();
    }

    @Inject(method = "setRainTime", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$setRainTime(int ticks, CallbackInfo ci) {
        if (WeatherWriteBridge.handleSetRainTime((WorldInfo) (Object) this, ticks)) ci.cancel();
    }

    @Inject(method = "setThunderTime", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$setThunderTime(int ticks, CallbackInfo ci) {
        if (WeatherWriteBridge.handleSetThunderTime((WorldInfo) (Object) this, ticks)) ci.cancel();
    }
}
