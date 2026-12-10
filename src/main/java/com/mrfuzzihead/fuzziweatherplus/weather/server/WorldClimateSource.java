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
        BiomeGenBase biome = world.getBiomeGenForCoords(blockX, blockZ);
        double temperature = biome == null ? 0.5D : biome.temperature;
        double humidity = biome == null ? 0.5D : biome.rainfall;
        double elevation = world.getHeightValue(blockX, blockZ);
        return new BiomeClimate(temperature, humidity, elevation);
    }
}
