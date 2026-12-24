package com.mrfuzzihead.fuzziweatherplus.gametest;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

import cpw.mods.fml.common.Loader;
import ic2.core.Ic2Items;
import ic2.core.block.generator.tileentity.TileEntitySolarGenerator;

/**
 * Real IC2 solar-panel test for the generic weather context.
 *
 * <p>
 * IC2's solar generator checks {@code world.isRaining()} inside its tile tick. With the context layer that call
 * resolves at the panel position, so a panel outside the debug field should still see sun while the global flag is
 * on for a storm elsewhere. Without the context layer it would stop globally.
 * </p>
 */
public final class IC2SolarGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private IC2SolarGameTests() {}

    public static int[] run(WorldServer world) {
        int[] totals = new int[] { 0, 0 };
        if (!Loader.isModLoaded("IC2")) return totals;

        ItemStack solar = Ic2Items.solarPanel;
        if (solar == null || solar.getItem() == null) {
            check("IC2 solar panel item is available", false, totals);
            return totals;
        }

        Block block = Block.getBlockFromItem(solar.getItem());
        int meta = solar.getItemDamage();
        int[] insidePos = findPosition(world, true);
        int[] outsidePos = findPosition(world, false);
        if (insidePos == null || outsidePos == null) {
            System.out.println("[FWP-GAMETEST] info no non-desert surface positions for IC2 solar checks; skipping");
            return totals;
        }
        check("IC2 found a usable position inside the blob", true, totals);
        check("IC2 found a usable position outside the blob", true, totals);

        long oldTime = world.getWorldTime();
        world.setWorldTime(6000L);

        TileEntitySolarGenerator inside = placePanel(world, block, meta, insidePos[0], insidePos[1]);
        TileEntitySolarGenerator outside = placePanel(world, block, meta, outsidePos[0], outsidePos[1]);
        check("IC2 solar panel placed inside the blob", inside != null, totals);
        check("IC2 solar panel placed outside the blob", outside != null, totals);
        if (inside == null || outside == null) {
            world.setWorldTime(oldTime);
            return totals;
        }

        // Force the 128-tick sun-visibility update to run on the next tick.
        inside.ticker = 127;
        outside.ticker = 127;
        long start = world.getTotalWorldTime();
        while (world.getTotalWorldTime() < start + 5L) {
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
                break;
            }
        }

        check("IC2 solar panel inside local rain sees no sun", !inside.sunIsVisible, totals);
        check("IC2 solar panel outside local rain sees sun despite the global flag", outside.sunIsVisible, totals);

        world.setBlockToAir(inside.xCoord, inside.yCoord, inside.zCoord);
        world.setBlockToAir(outside.xCoord, outside.yCoord, outside.zCoord);
        world.setWorldTime(oldTime);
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
                if (biome == BiomeGenBase.desert || biome == BiomeGenBase.desertHills) continue;
                int y = world.getPrecipitationHeight(x, z);
                if (world.canBlockSeeTheSky(x, y + 1, z)) return new int[] { x, z };
            }
        }
        return null;
    }

    private static TileEntitySolarGenerator placePanel(WorldServer world, Block block, int meta, int x, int z) {
        int y = world.getPrecipitationHeight(x, z);
        world.setBlock(x, y, z, block, meta, 3);
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof TileEntitySolarGenerator ? (TileEntitySolarGenerator) tile : null;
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
