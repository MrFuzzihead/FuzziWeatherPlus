package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

import cpw.mods.fml.common.Loader;
import forestry.api.apiculture.EnumBeeType;
import forestry.api.core.BiomeHelper;
import forestry.api.core.IErrorState;
import forestry.apiculture.blocks.BlockApicultureType;
import forestry.apiculture.genetics.BeeDefinition;
import forestry.apiculture.tiles.TileApiary;
import forestry.core.errors.EnumErrorCode;
import forestry.plugins.PluginApiculture;

/**
 * Real Forestry apiary test for the optional late Bee mixin.
 *
 * <p>
 * Places a Meadows queen in an apiary inside the debug rain field and one outside it, starts the probe in global
 * mode, and asks both apiaries' beekeeping logic to evaluate their errors. Without the compat mixin both apiaries
 * see the global {@code world.isRaining()} and report {@link EnumErrorCode#IS_RAINING}; with it, the outside apiary
 * has that error removed and can work.
 * </p>
 */
public final class ForestryGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private ForestryGameTests() {}

    public static int[] run(WorldServer world) {
        int[] totals = new int[] { 0, 0 };
        if (!Loader.isModLoaded("Forestry")) return totals;

        int[] insidePos = findPosition(world, true);
        int[] outsidePos = findPosition(world, false);
        if (insidePos == null) {
            // The CI test world can spawn on an ocean/desert seed with no rain-capable biome inside
            // the 64-block debug blob. This is an optional Forestry integration check; skip it rather
            // than failing the whole server gate on world-generation luck.
            System.out.println(
                "[FWP-GAMETEST] info no rain-capable biome inside the 64-block blob; skipping Forestry apiary checks");
            return totals;
        }
        check("Forestry found a rain-capable position inside the blob", true, totals);
        check("Forestry found a rain-capable position outside the blob", outsidePos != null, totals);
        if (outsidePos == null) return totals;

        Block apiaryBlock = PluginApiculture.blocks.apiculture;
        int apiaryMeta = BlockApicultureType.APIARY.getMeta();
        TileApiary inside = placeApiary(world, apiaryBlock, apiaryMeta, insidePos[0], insidePos[1]);
        TileApiary outside = placeApiary(world, apiaryBlock, apiaryMeta, outsidePos[0], outsidePos[1]);

        check("Forestry apiary placed inside the blob", inside != null, totals);
        check("Forestry apiary placed outside the blob", outside != null, totals);
        if (inside == null || outside == null) return totals;

        inside.getBeeInventory()
            .setQueen(BeeDefinition.MEADOWS.getMemberStack(EnumBeeType.QUEEN));
        outside.getBeeInventory()
            .setQueen(BeeDefinition.MEADOWS.getMemberStack(EnumBeeType.QUEEN));

        // Let the apiaries tick naturally so the thread-local tile-position context is active when
        // Forestry evaluates world.isRaining(). Calling canWork() directly from the test thread would
        // bypass the context and only prove the global behaviour.
        long startTick = world.getTotalWorldTime();
        while (world.getTotalWorldTime() < startTick + 20L) {
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
                check("Forestry apiary wait interrupted", false, totals);
                return totals;
            }
        }

        Set<IErrorState> insideErrors = inside.getErrorLogic()
            .getErrorStates();
        Set<IErrorState> outsideErrors = outside.getErrorLogic()
            .getErrorStates();

        System.out.println("[FWP-GAMETEST] info apiary inside errors: " + insideErrors);
        System.out.println("[FWP-GAMETEST] info apiary outside errors: " + outsideErrors);

        check(
            "Forestry apiary inside local rain reports IS_RAINING",
            insideErrors.contains(EnumErrorCode.IS_RAINING),
            totals);
        check(
            "Forestry apiary outside local rain has IS_RAINING filtered out",
            !outsideErrors.contains(EnumErrorCode.IS_RAINING),
            totals);

        world.setBlockToAir(inside.xCoord, inside.yCoord, inside.zCoord);
        world.setBlockToAir(outside.xCoord, outside.yCoord, outside.zCoord);
        return totals;
    }

    private static int[] findPosition(WorldServer world, boolean inside) {
        for (int radius = 0; radius <= 140; radius += 4) {
            int samples = Math.max(1, radius / 4);
            for (int i = 0; i <= samples; i++) {
                double angle = (Math.PI * 2.0D * i) / samples;
                int x = (int) Math.round(Math.cos(angle) * radius);
                int z = (int) Math.round(Math.sin(angle) * radius);
                if (inside && radius > 60) continue;
                if (!inside && radius < 90) continue;

                BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
                if (BiomeHelper.canRainOrSnow(biome)) return new int[] { x, z };
            }
        }
        return null;
    }

    private static TileApiary placeApiary(WorldServer world, Block block, int meta, int x, int z) {
        int y = Math.max(5, world.getPrecipitationHeight(x, z));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                world.setBlock(x + dx, y - 1, z + dz, Blocks.grass);
                if (dx != 0 || dz != 0) {
                    world.setBlock(x + dx, y, z + dz, Blocks.yellow_flower);
                }
            }
        }

        world.setBlock(x, y, z, block, meta, 3);
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileApiary) {
            return (TileApiary) tile;
        }

        // Some worlds/tile creation paths need the block update to create the tile.
        world.markBlockForUpdate(x, y, z);
        tile = world.getTileEntity(x, y, z);
        return tile instanceof TileApiary ? (TileApiary) tile : null;
    }

    private static void check(String description, boolean condition, int[] totals) {
        totals[1]++;
        if (condition) {
            System.out.println(PASS + description);
        } else {
            totals[0]++;
            System.out.println(FAIL + description);
        }
    }
}
