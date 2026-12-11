package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.world.WorldProvider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mrfuzzihead.fuzziweatherplus.Config;

/**
 * Sleep should advance time, not clear localized weather. Cancel vanilla's sleep weather reset unless the user
 * explicitly opts into clearing storms on sleep.
 */
@Mixin(WorldProvider.class)
public abstract class WorldProviderMixin {

    @Inject(method = "resetRainAndThunder", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void fuzziWeatherPlus$resetRainAndThunderOnSleep(CallbackInfo ci) {
        if (Config.isLocalizedWeatherEnabled() && !Config.clearStormsOnSleep) ci.cancel();
    }
}
