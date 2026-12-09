package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherContext;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;

/**
 * Pushes the block position while {@code Block.updateTick} runs, so blocks that check
 * {@code world.isRaining()} during random/scheduled ticks get the local answer.
 *
 * <p>
 * There are three block-tick paths in {@code WorldServer}: the random-tick loop in
 * {@code func_147456_g}, the immediate scheduled-update path in {@code scheduleBlockUpdateWithPriority}, and the
 * normal pending-tick path in {@code tickUpdates}. Each needs its own wrap.
 * </p>
 */
@Mixin(WorldServer.class)
public abstract class WorldServerMixin {

    @WrapOperation(
        method = "func_147456_g",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;updateTick(Lnet/minecraft/world/World;IIILjava/util/Random;)V"),
        require = 1)
    private void fuzziWeatherPlus$wrapRandomBlockTick(Block block, World world, int x, int y, int z, Random random,
        Operation<Void> original) {
        fuzziWeatherPlus$runBlockTick(block, world, x, y, z, random, original);
    }

    @WrapOperation(
        method = "tickUpdates",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;updateTick(Lnet/minecraft/world/World;IIILjava/util/Random;)V"),
        require = 1)
    private void fuzziWeatherPlus$wrapScheduledBlockTick(Block block, World world, int x, int y, int z, Random random,
        Operation<Void> original) {
        fuzziWeatherPlus$runBlockTick(block, world, x, y, z, random, original);
    }

    @WrapOperation(
        method = "scheduleBlockUpdateWithPriority",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;updateTick(Lnet/minecraft/world/World;IIILjava/util/Random;)V"),
        require = 1)
    private void fuzziWeatherPlus$wrapImmediateBlockTick(Block block, World world, int x, int y, int z, Random random,
        Operation<Void> original) {
        fuzziWeatherPlus$runBlockTick(block, world, x, y, z, random, original);
    }

    @Unique
    private static void fuzziWeatherPlus$runBlockTick(Block block, World world, int x, int y, int z, Random random,
        Operation<Void> original) {
        if (world == null || !WeatherTruth.isActive(world)) {
            original.call(block, world, x, y, z, random);
            return;
        }

        WeatherContext.push(world, x + 0.5D, y + 0.5D, z + 0.5D);
        try {
            original.call(block, world, x, y, z, random);
        } finally {
            WeatherContext.pop();
        }
    }
}
