package com.mrfuzzihead.fuzziweatherplus.weather.server;

import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.mrfuzzihead.fuzziweatherplus.climate.BiomeClimate;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSource;

/** Minecraft adapter for the static biome/elevation baseline. */
public final class WorldClimateSource implements ClimateSource {

    private final World world;

    public WorldClimateSource(World world) {
        this.world = world;
    }

    @Override
    public BiomeClimate sample(double x, double z) {
        int blockX = MathHelper.floor_double(x);
        int blockZ = MathHelper.floor_double(z);
        BiomeGenBase biome = null;
        double elevation = 64.0D;
        try {
            biome = world.getBiomeGenForCoords(blockX, blockZ);
            // Height queries on unloaded chunks generate terrain; keep grid initialization bounded to loaded chunks.
            if (world.blockExists(blockX, 0, blockZ)) elevation = world.getHeightValue(blockX, blockZ);
        } catch (RuntimeException ignored) {
            // A client can still ask for a sample while the old world is being unloaded and its chunk
            // cache is already empty. Use the neutral baseline instead of crashing the render thread.
        }
        double temperature = biome == null ? 0.5D : biome.temperature;
        double humidity = biome == null ? 0.5D : biome.rainfall;
        return new BiomeClimate(temperature, humidity, elevation);
    }
}
