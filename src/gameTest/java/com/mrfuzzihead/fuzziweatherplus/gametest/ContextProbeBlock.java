package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.World;

/**
 * Game-test-only block that records the result of global weather queries during a scheduled block tick.
 * This verifies the block-tick side of the weather context.
 */
public final class ContextProbeBlock extends Block {

    private static final Map<String, Boolean> RAIN = new ConcurrentHashMap<String, Boolean>();
    private static final Map<String, Boolean> THUNDER = new ConcurrentHashMap<String, Boolean>();

    public ContextProbeBlock() {
        super(Material.rock);
        setBlockName("fwp_context_probe");
        setBlockTextureName("minecraft:stone");
    }

    @Override
    public void updateTick(World world, int x, int y, int z, Random random) {
        RAIN.put(key(x, y, z), world.isRaining());
        THUNDER.put(key(x, y, z), world.isThundering());
    }

    public static void clear() {
        RAIN.clear();
        THUNDER.clear();
    }

    public static boolean hasResult(int x, int y, int z) {
        return RAIN.containsKey(key(x, y, z));
    }

    public static boolean rainAt(int x, int y, int z) {
        return Boolean.TRUE.equals(RAIN.get(key(x, y, z)));
    }

    public static boolean thunderAt(int x, int y, int z) {
        return Boolean.TRUE.equals(THUNDER.get(key(x, y, z)));
    }

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }
}
