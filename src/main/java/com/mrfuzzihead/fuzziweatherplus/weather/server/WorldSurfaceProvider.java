package com.mrfuzzihead.fuzziweatherplus.weather.server;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;

/**
 * Read-only Minecraft adapter for the M6.2d surface/terrain seam. Supplies surface height, a coarse land-cover proxy
 * (water/ice/vegetation/land) and vegetation fraction; it never edits blocks or adds gameplay behavior. The grid
 * initializes lazily, so these lookups are bounded to grid initialization rather than per-tick sampling.
 */
public final class WorldSurfaceProvider implements GridSurfaceProvider {

    private final World world;

    public WorldSurfaceProvider(World world) {
        if (world == null) throw new IllegalArgumentException("world");
        this.world = world;
    }

    @Override
    public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds, ClimateSample backgroundSample) {
        double fallbackElevation = backgroundSample == null ? 64.0D : backgroundSample.elevationMeters;
        int blockX = MathHelper.floor_double(x);
        int blockZ = MathHelper.floor_double(z);
        try {
            if (!world.blockExists(blockX, 0, blockZ)) {
                return GridSurfaceProperties.simple(fallbackElevation);
            }
            int height = world.getHeightValue(blockX, blockZ);
            double elevation = height > 0 ? height : fallbackElevation;
            int blockY = Math.max(0, Math.min(255, height - 1));
            Block block = world.getBlock(blockX, blockY, blockZ);
            SurfaceType type;
            if (block == Blocks.water || block == Blocks.flowing_water) {
                type = SurfaceType.WATER;
            } else if (block == Blocks.ice || block == Blocks.snow_layer || block == Blocks.snow) {
                type = SurfaceType.ICE;
            } else {
                BiomeGenBase biome = world.getBiomeGenForCoords(blockX, blockZ);
                if (biome == null) {
                    type = SurfaceType.LAND;
                } else if (biome.temperature <= 0.15F) {
                    type = SurfaceType.ICE;
                } else if (biome.rainfall >= 0.5F) {
                    type = SurfaceType.VEGETATION;
                } else {
                    type = SurfaceType.LAND;
                }
                double vegetation = biome == null ? 0.0D : Math.max(0.0D, Math.min(1.0D, biome.rainfall));
                return new GridSurfaceProperties(elevation, type, vegetation);
            }
            return new GridSurfaceProperties(elevation, type, 0.0D);
        } catch (RuntimeException ignored) {
            return GridSurfaceProperties.simple(fallbackElevation);
        }
    }
}
