package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.block.BlockCauldron;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;

/**
 * Makes cauldrons respect the local precipitation field while the debug probe is active.
 *
 * <p>
 * {@code WorldServer.updateBlocks} decides whether to call {@code fillWithRain} from the global rain flag and
 * the biome's {@code canSpawnLightningBolt}. The global flag is intentionally shared during Stage 1, so the
 * positional decision has to happen here: a cauldron in a dry area must not fill just because a player is
 * standing in a storm elsewhere.
 * </p>
 */
@Mixin(BlockCauldron.class)
public abstract class BlockCauldronMixin {

    @Inject(method = "fillWithRain", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$fillWithRain(World world, int x, int y, int z, CallbackInfo ci) {
        if (!WeatherTruth.isActive(world)) return;
        if (!WeatherTruth.isPrecipitatingAt(world, x, z)) ci.cancel();
    }
}
