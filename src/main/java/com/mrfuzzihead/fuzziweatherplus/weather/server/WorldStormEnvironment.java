package com.mrfuzzihead.fuzziweatherplus.weather.server;

import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEnvironment;

/**
 * Temporary Minecraft adapter for the prototype environment. It is deliberately simple: a deterministic wind
 * oscillation plus biome rainfall. It is not the final climate/wind model.
 */
public final class WorldStormEnvironment implements StormEnvironment {

    private final World world;

    public WorldStormEnvironment(World world) {
        this.world = world;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return 6.0D + 3.0D * Math.sin((x + z) / 1200.0D + timeSeconds / 600.0D);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return 2.0D + 2.0D * Math.cos((x - z) / 900.0D + timeSeconds / 750.0D);
    }

    @Override
    public double moistureSupplyAt(double x, double z, double timeSeconds) {
        BiomeGenBase biome = world.getBiomeGenForCoords(MathHelper.floor_double(x), MathHelper.floor_double(z));
        double rainfall = biome == null ? 0.5D : biome.rainfall;
        return Math.max(0.0D, Math.min(1.0D, 0.15D + rainfall * 0.8D));
    }

    @Override
    public double temperatureAt(double x, double z, double timeSeconds) {
        BiomeGenBase biome = world.getBiomeGenForCoords(MathHelper.floor_double(x), MathHelper.floor_double(z));
        return biome == null ? 0.5D : biome.temperature;
    }
}
