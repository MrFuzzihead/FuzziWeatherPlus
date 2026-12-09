package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherContext;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;

/**
 * Positional rain/snow truth and the generic tick-position context for the localized-weather probe.
 *
 * <p>
 * Positional vanilla methods are made exact. The global methods are made context-aware: while a tile, entity or
 * block tick is running, the current object's position is on a thread-local stack, and
 * {@code World.isRaining()}/{@code getRainStrength()} answer from the local field at that position. Outside a
 * positioned tick they fall through to the global policy. When no local weather is active, nothing is pushed and
 * vanilla behavior is untouched.
 * </p>
 */
@Mixin(World.class)
public abstract class WorldMixin {

    @Inject(method = "updateWeatherBody", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void fuzziWeatherPlus$updateWeatherBody(CallbackInfo ci) {
        if (com.mrfuzzihead.fuzziweatherplus.Config.isLocalizedWeatherEnabled()) ci.cancel();
    }

    @Inject(method = "isRaining", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$isRaining(CallbackInfoReturnable<Boolean> cir) {
        World world = (World) (Object) this;
        if (!WeatherContext.isPositioned(world) || !WeatherTruth.isActive(world)) return;
        cir.setReturnValue(WeatherContext.intensityAtCurrent(world) > 0.2F);
    }

    @Inject(method = "getRainStrength", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$getRainStrength(float partialTicks, CallbackInfoReturnable<Float> cir) {
        World world = (World) (Object) this;
        if (!WeatherContext.isPositioned(world) || !WeatherTruth.isActive(world)) return;
        cir.setReturnValue(WeatherContext.intensityAtCurrent(world));
    }

    @Inject(method = "isThundering", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$isThundering(CallbackInfoReturnable<Boolean> cir) {
        World world = (World) (Object) this;
        if (!WeatherContext.isPositioned(world) || !WeatherTruth.isActive(world)) return;
        cir.setReturnValue(WeatherTruth.isThunderingAtCurrent(world));
    }

    @Inject(method = "getWeightedThunderStrength", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$getWeightedThunderStrength(float partialTicks, CallbackInfoReturnable<Float> cir) {
        World world = (World) (Object) this;
        if (!WeatherContext.isPositioned(world) || !WeatherTruth.isActive(world)) return;
        cir.setReturnValue(WeatherTruth.getThunderStrengthAtCurrent(world));
    }

    @Inject(method = "canLightningStrikeAt", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$canLightningStrikeAt(int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        World world = (World) (Object) this;
        if (!WeatherTruth.isActive(world)) return;
        if (!WeatherTruth.isPrecipitatingAt(world, x, z)) cir.setReturnValue(false);
    }

    @Inject(method = "func_147478_e", at = @At("HEAD"), cancellable = true, require = 1)
    private void fuzziWeatherPlus$canSnowAtBody(int x, int y, int z, boolean checkLight,
        CallbackInfoReturnable<Boolean> cir) {
        World world = (World) (Object) this;
        if (!WeatherTruth.isActive(world)) return;
        if (!WeatherTruth.isPrecipitatingAt(world, x, z) || !WeatherTruth.isSnowingAt(world, x, z)) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(
        method = "updateEntities",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/tileentity/TileEntity;updateEntity()V"),
        require = 1)
    private void fuzziWeatherPlus$wrapTileEntity(TileEntity tile, Operation<Void> original) {
        World world = tile.getWorldObj();
        if (world == null || !WeatherTruth.isActive(world)) {
            original.call(tile);
            return;
        }

        WeatherContext.push(world, tile.xCoord + 0.5D, tile.yCoord + 0.5D, tile.zCoord + 0.5D);
        try {
            original.call(tile);
        } finally {
            WeatherContext.pop();
        }
    }

    @WrapOperation(
        method = "updateEntities",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;onUpdate()V"),
        require = 1)
    private void fuzziWeatherPlus$wrapWeatherEffectEntity(Entity entity, Operation<Void> original) {
        fuzziWeatherPlus$runEntityTick(entity, original);
    }

    @WrapOperation(
        method = "updateEntityWithOptionalForce",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;onUpdate()V"),
        require = 1)
    private void fuzziWeatherPlus$wrapEntity(Entity entity, Operation<Void> original) {
        fuzziWeatherPlus$runEntityTick(entity, original);
    }

    @Unique
    private static void fuzziWeatherPlus$runEntityTick(Entity entity, Operation<Void> original) {
        World world = entity.worldObj;
        if (world == null || !WeatherTruth.isActive(world)) {
            original.call(entity);
            return;
        }

        WeatherContext.push(world, entity.posX, entity.posY, entity.posZ);
        try {
            original.call(entity);
        } finally {
            WeatherContext.pop();
        }
    }
}
