package com.mrfuzzihead.fuzziweatherplus.weather.exposure.server;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;

/**
 * Server-side roof and heat block classification. Vanilla blocks are recognized without touching optional mod
 * classes, and configured registry names are resolved lazily into an allowlist.
 */
public final class ShelterBlockRegistry {

    private static final Set<Block> MANUAL_GLASS = Collections.newSetFromMap(new ConcurrentHashMap<Block, Boolean>());
    private static final Set<Block> MANUAL_LEAVES = Collections.newSetFromMap(new ConcurrentHashMap<Block, Boolean>());
    private static final Set<Block> MANUAL_HEAT = Collections.newSetFromMap(new ConcurrentHashMap<Block, Boolean>());

    private static volatile Set<Block> configuredGlass = Collections.emptySet();
    private static volatile Set<Block> configuredHeat = Collections.emptySet();
    private static String lastGlassNames;
    private static String lastHeatNames;

    private ShelterBlockRegistry() {}

    public static void registerGlass(Block block) {
        if (block != null) MANUAL_GLASS.add(block);
    }

    public static void registerLeaves(Block block) {
        if (block != null) MANUAL_LEAVES.add(block);
    }

    public static void registerHeat(Block block) {
        if (block != null) MANUAL_HEAT.add(block);
    }

    /** Rebuilds the configured allowlists from {@code glassBlockNames} and {@code heatBlockNames}. */
    public static synchronized void refresh(ExposureConfig config) {
        ExposureConfig cfg = config == null ? ExposureConfig.defaults() : config;
        String glassNames = cfg.getGlassBlockNames();
        String heatNames = cfg.getHeatBlockNames();
        if (glassNames.equals(lastGlassNames) && heatNames.equals(lastHeatNames)) {
            return;
        }
        configuredGlass = Collections.unmodifiableSet(resolveNames(glassNames));
        configuredHeat = Collections.unmodifiableSet(resolveNames(heatNames));
        lastGlassNames = glassNames;
        lastHeatNames = heatNames;
    }

    public static boolean isGlass(Block block) {
        return isGlassBlock(block);
    }

    public static boolean isGlassBlock(Block block) {
        if (block == null) return false;
        if (block == Blocks.glass || block == Blocks.stained_glass
            || block == Blocks.glass_pane
            || block == Blocks.stained_glass_pane) {
            return true;
        }
        if (block.getMaterial() == Material.glass) return true;
        return configuredGlass.contains(block) || MANUAL_GLASS.contains(block);
    }

    public static boolean isLeaves(Block block) {
        return isLeavesBlock(block);
    }

    public static boolean isLeavesBlock(Block block) {
        if (block == null) return false;
        if (block == Blocks.leaves || block == Blocks.leaves2) return true;
        if (block.getMaterial() == Material.leaves) return true;
        if (MANUAL_LEAVES.contains(block)) return true;
        try {
            return block.isLeaves(null, 0, 0, 0);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean isSolidRoof(Block block) {
        if (block == null) return false;
        if (block == Blocks.air || block.getMaterial() == Material.air) return false;
        Material material = block.getMaterial();
        if (material == null || material.isLiquid() || material == Material.fire) return false;
        if (isGlass(block) || isLeaves(block)) return false;
        if (!material.blocksMovement()) return false;
        return block.isOpaqueCube();
    }

    public static boolean isHeat(Block block) {
        return isHeatBlock(block);
    }

    public static boolean isHeatBlock(Block block) {
        if (block == null) return false;
        if (block == Blocks.fire || block == Blocks.lava
            || block == Blocks.flowing_lava
            || block == Blocks.lit_furnace) {
            return true;
        }
        Material material = block.getMaterial();
        if (material == Material.fire || material == Material.lava) return true;
        return configuredHeat.contains(block) || MANUAL_HEAT.contains(block);
    }

    /** Returns the shelter class of a roof block, or null when the block is not a roof. */
    public static ShelterClass classify(Block block) {
        if (isGlass(block)) return ShelterClass.GLASS;
        if (isLeaves(block)) return ShelterClass.LEAVES;
        if (isSolidRoof(block)) return ShelterClass.SOLID;
        return null;
    }

    private static Set<Block> resolveNames(String names) {
        Set<Block> resolved = new LinkedHashSet<Block>();
        if (names == null) return resolved;
        String[] parts = names.split(",");
        for (String part : parts) {
            String name = part == null ? "" : part.trim();
            if (name.isEmpty()) continue;
            Block block = resolveName(name);
            if (block != null) resolved.add(block);
        }
        return resolved;
    }

    private static Block resolveName(String name) {
        try {
            Block block = Block.getBlockFromName(name);
            if (block != null) return block;
            if (!name.contains(":")) {
                return Block.getBlockFromName("minecraft:" + name);
            }
            int separator = name.indexOf(':');
            if (separator >= 0 && separator + 1 < name.length()) {
                return Block.getBlockFromName(name.substring(separator + 1));
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }
}
