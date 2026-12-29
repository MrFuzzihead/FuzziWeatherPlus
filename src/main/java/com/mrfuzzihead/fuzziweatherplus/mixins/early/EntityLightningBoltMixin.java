package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mrfuzzihead.fuzziweatherplus.weather.server.LocalizedLightningBolt;

/**
 * Suppresses the built-in global vanilla thunder sound for localized-weather CG bolts; the client schedules one
 * distance/power-scaled thunder sound from the synced lightning strike instead. Vanilla/natural bolts and the
 * low-volume explosion sound remain untouched.
 */
@Mixin(EntityLightningBolt.class)
public abstract class EntityLightningBoltMixin {

    @Redirect(
        method = "onUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playSoundEffect(DDDLjava/lang/String;FF)V"),
        require = 1)
    private void fuzziWeatherPlus$suppressLocalizedThunder(World world, double x, double y, double z, String soundName,
        float volume, float pitch) {
        if ((Object) this instanceof LocalizedLightningBolt && "ambient.weather.thunder".equals(soundName)) return;
        world.playSoundEffect(x, y, z, soundName, volume, pitch);
    }
}
