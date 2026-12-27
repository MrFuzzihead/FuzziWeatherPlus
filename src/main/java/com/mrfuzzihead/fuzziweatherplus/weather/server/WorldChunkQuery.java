package com.mrfuzzihead.fuzziweatherplus.weather.server;

import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.climate.domain.ChunkAwareClimateDomainAdapter;

/**
 * Minecraft/server adapter binding M6.3f climate domains to a world's dimension, loaded chunk provider and (when
 * available) world border. Minecraft 1.7.10 has no vanilla world border API; reflective lookup is used if a
 * mod/backport
 * provides one, otherwise the border check is open (legacy worlds).
 */
public final class WorldChunkQuery implements ChunkAwareClimateDomainAdapter.ChunkQuery {

    private final World world;
    private final int dimensionId;

    public WorldChunkQuery(World world) {
        if (world == null) throw new IllegalArgumentException("world");
        this.world = world;
        this.dimensionId = world.provider == null ? 0 : world.provider.dimensionId;
    }

    @Override
    public int dimensionId() {
        return dimensionId;
    }

    @Override
    public boolean isChunkLoaded(int chunkX, int chunkZ) {
        if (world.getChunkProvider() == null) return false;
        try {
            return world.getChunkProvider()
                .chunkExists(chunkX, chunkZ);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public boolean isInsideWorldBorder(double x, double z) {
        try {
            java.lang.reflect.Method method = world.getClass()
                .getMethod("getWorldBorder");
            Object border = method.invoke(world);
            if (border != null) {
                java.lang.reflect.Method contains = border.getClass()
                    .getMethod("contains", double.class, double.class);
                Object result = contains.invoke(border, x, z);
                if (result instanceof Boolean) return ((Boolean) result).booleanValue();
            }
        } catch (Throwable ignored) {
            // 1.7.10 has no vanilla world border; open by default for legacy worlds.
        }
        return true;
    }
}
