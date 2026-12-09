package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Random;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherContext;

import cpw.mods.fml.common.Loader;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.block.tile.TileTeruTeruBozu;

/**
 * Real Botania weather-writer test.
 *
 * <p>
 * TileTeruTeruBozu calls {@code world.getWorldInfo().setRaining(false)} from its tile tick. With the bridge and
 * tile context active, that should clear the local weather field instead of fighting the localized system.
 * </p>
 */
public final class BotaniaGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private BotaniaGameTests() {}

    public static int[] run(WorldServer world) {
        int[] totals = new int[] { 0, 0 };
        if (!Loader.isModLoaded("Botania")) return totals;

        int x = 300;
        int y = 120;
        int z = 300;
        world.setBlock(x, y, z, ModBlocks.teruTeruBozu);
        TileEntity tile = world.getTileEntity(x, y, z);
        check("Botania TeruTeruBozu placed", tile instanceof TileTeruTeruBozu, totals);
        if (!(tile instanceof TileTeruTeruBozu)) {
            world.setBlockToAir(x, y, z);
            return totals;
        }

        DebugWeather.start(world, x + 0.5D, z + 0.5D, 64.0D, 1.0F, false, true);
        boolean wet = DebugWeather.intensityAt(world, x + 0.5D, z + 0.5D) > 0.99F;
        check("Botania writer has a local rain field", wet, totals);

        boolean cleared = false;
        for (int attempt = 0; attempt < 50 && !cleared; attempt++) {
            world.rand.setSeed(seedWithZeroRainRoll());
            WeatherContext.push(world, x + 0.5D, y + 0.5D, z + 0.5D);
            try {
                ((TileTeruTeruBozu) tile).updateEntity();
            } finally {
                WeatherContext.pop();
            }
            cleared = DebugWeather.intensityAt(world, x + 0.5D, z + 0.5D) <= 0.0F;
        }

        check("Botania TeruTeruBozu clears the local field through the bridge", cleared, totals);
        check("weather context did not leak from the Botania write", !WeatherContext.isPositioned(world), totals);

        DebugWeather.stop(world);
        world.setBlockToAir(x, y, z);
        return totals;
    }

    private static long seedWithZeroRainRoll() {
        for (long seed = 0L; seed < 100000L; seed++) {
            if (new Random(seed).nextInt(9600) == 0) return seed;
        }
        return 0L;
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
