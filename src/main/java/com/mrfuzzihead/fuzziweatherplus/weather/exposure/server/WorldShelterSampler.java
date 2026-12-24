package com.mrfuzzihead.fuzziweatherplus.weather.exposure.server;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;

/** Samples overhead roof cover, nearby heat and daylight against a real {@link World}. */
public final class WorldShelterSampler {

    private static final double WORLD_LIMIT = 30000000.0D;

    private WorldShelterSampler() {}

    /**
     * Samples shelter and heat at a position. The roof scan starts at the block above the player's feet/eye
     * cell, {@code floor(y + 1.0)}, and walks upward for at most {@code shelterScanHeight} blocks. Only loaded
     * chunks are inspected.
     */
    public static ShelterSample sample(World world, double x, double y, double z, ExposureConfig config) {
        ExposureConfig cfg = config == null ? ExposureConfig.defaults() : config;
        ShelterBlockRegistry.refresh(cfg);
        if (world == null || world.provider == null) return ShelterSample.open();
        if (!isFinite(x) || !isFinite(y) || !isFinite(z)) return ShelterSample.open();
        if (x < -WORLD_LIMIT || x >= WORLD_LIMIT || z < -WORLD_LIMIT || z >= WORLD_LIMIT) {
            return ShelterSample.open();
        }
        if (y < 0.0D || y >= 256.0D) return ShelterSample.open();

        int blockX = floor(x);
        int blockZ = floor(z);
        if (!isChunkLoaded(world, blockX, blockZ)) return ShelterSample.open();

        int scanHeight = clampInt(cfg.getShelterScanHeight(), 0, 256);
        int scanStartY = floor(y + 1.0D);

        ShelterClass resultClass = ShelterClass.OPEN;
        double rainBlock = ShelterClass.OPEN.getRainBlock();
        double windBlock = ShelterClass.OPEN.getWindBlock();
        double sunTransmission = ShelterClass.OPEN.getSunTransmission();
        int firstRoofDistance = -1;
        String firstRoofName = "";
        boolean sawRoof = false;

        for (int offset = 0; offset < scanHeight; offset++) {
            int blockY = scanStartY + offset;
            if (blockY < 0) continue;
            if (blockY >= 256) break;
            if (!world.blockExists(blockX, blockY, blockZ)) break;

            Block block = world.getBlock(blockX, blockY, blockZ);
            if (block == null || block == Blocks.air) continue;
            Material material = block.getMaterial();
            if (material == null || material == Material.air || material.isLiquid()) continue;

            ShelterClass roofClass = ShelterBlockRegistry.classify(block);
            if (roofClass == null) continue;

            if (!sawRoof) {
                sawRoof = true;
                // Distance 1 is the first scanned cell above the sample cell.
                firstRoofDistance = offset + 1;
                firstRoofName = registryName(block);
            }
            rainBlock = Math.max(rainBlock, roofClass.getRainBlock());
            windBlock = Math.max(windBlock, roofClass.getWindBlock());
            sunTransmission = Math.min(sunTransmission, roofClass.getSunTransmission());
            if (rank(roofClass) > rank(resultClass)) {
                resultClass = roofClass;
            }
            if (roofClass == ShelterClass.SOLID) break;
        }

        // Diagnostic only: non-roof blocks can clear the height map sky check without forming shelter, so the
        // block scan above remains the classifier.
        boolean canSeeSky = safeCanSeeSky(world, blockX, Math.min(255, Math.max(0, scanStartY)), blockZ);
        if (!sawRoof && canSeeSky && resultClass != ShelterClass.OPEN) {
            resultClass = ShelterClass.OPEN;
        }

        double heat = sampleHeat(world, x, y, z, cfg);
        if (!sawRoof) {
            if (heat <= 0.0D) return ShelterSample.open();
            return new ShelterSample(
                ShelterClass.OPEN,
                ShelterClass.OPEN.getRainBlock(),
                ShelterClass.OPEN.getWindBlock(),
                ShelterClass.OPEN.getSunTransmission(),
                heat,
                -1,
                "");
        }
        return new ShelterSample(
            resultClass,
            rainBlock,
            windBlock,
            sunTransmission,
            heat,
            firstRoofDistance,
            firstRoofName);
    }

    /** Daylight transmission from the vanilla celestial angle, clamped to 0..1. */
    public static double daylight01(World world) {
        if (world == null || world.provider == null) return 0.0D;
        if (world.provider.hasNoSky) return 0.0D;
        try {
            float celestialAngle = world.getCelestialAngle(1.0F);
            double cosine = Math.cos((double) celestialAngle * Math.PI * 2.0D);
            return clamp01(cosine);
        } catch (RuntimeException e) {
            return 0.0D;
        }
    }

    private static double sampleHeat(World world, double x, double y, double z, ExposureConfig cfg) {
        int radius = clampInt(cfg.getHeatRadiusBlocks(), 0, 12);
        int centerX = floor(x);
        int centerY = floor(y);
        int centerZ = floor(z);

        if (radius <= 0) {
            if (centerY < 0 || centerY >= 256) return 0.0D;
            if (!world.blockExists(centerX, centerY, centerZ)) return 0.0D;
            return ShelterBlockRegistry.isHeat(world.getBlock(centerX, centerY, centerZ)) ? 1.0D : 0.0D;
        }

        double best = 0.0D;
        for (int dy = -radius; dy <= radius; dy++) {
            int blockY = centerY + dy;
            if (blockY < 0 || blockY >= 256) continue;
            for (int dx = -radius; dx <= radius; dx++) {
                int blockX = centerX + dx;
                for (int dz = -radius; dz <= radius; dz++) {
                    int blockZ = centerZ + dz;
                    if (!world.blockExists(blockX, blockY, blockZ)) continue;
                    Block block = world.getBlock(blockX, blockY, blockZ);
                    if (!ShelterBlockRegistry.isHeat(block)) continue;
                    double deltaX = (blockX + 0.5D) - x;
                    double deltaY = (blockY + 0.5D) - y;
                    double deltaZ = (blockZ + 0.5D) - z;
                    double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
                    if (distance >= radius) continue;
                    double heat = 1.0D - distance / radius;
                    if (heat > best) best = heat;
                }
            }
        }
        return clamp01(best);
    }

    private static boolean isChunkLoaded(World world, int blockX, int blockZ) {
        if (world.getChunkProvider() == null) return false;
        return world.getChunkProvider()
            .chunkExists(blockX >> 4, blockZ >> 4);
    }

    private static boolean safeCanSeeSky(World world, int x, int y, int z) {
        try {
            if (!world.blockExists(x, y, z)) return false;
            return world.canBlockSeeTheSky(x, y, z);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String registryName(Block block) {
        if (block == null) return "";
        try {
            String name = Block.blockRegistry.getNameForObject(block);
            if (name != null) return name;
        } catch (RuntimeException e) {
            // Fall through to the legacy unlocalized name.
        }
        String unlocalized = block.getUnlocalizedName();
        return unlocalized == null ? "" : unlocalized;
    }

    private static int rank(ShelterClass shelterClass) {
        if (shelterClass == ShelterClass.SOLID) return 3;
        if (shelterClass == ShelterClass.GLASS) return 2;
        if (shelterClass == ShelterClass.LEAVES) return 1;
        return 0;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0D;
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
